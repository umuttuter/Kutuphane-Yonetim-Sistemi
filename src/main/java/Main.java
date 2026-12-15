import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import ui.LibraryDashboard;

public class Main {

    private static final Color BG = new Color(245, 247, 251);
    private static final Color NAV = new Color(22, 33, 55);
    private static final Color NAV_CARD = new Color(31, 46, 73);
    private static final Color TEXT = new Color(35, 45, 65);
    private static final Color MUTED = new Color(112, 124, 145);
    private static final Color BLUE = new Color(57, 104, 210);
    private static final Color BLUE_DARK = new Color(43, 86, 184);
    private static final Color BORDER_DEFAULT = new Color(216, 224, 238);

    static CopyState state(String s) {
        return switch (s) {
            case "AVAILABLE" -> new Available();
            case "LOANED" -> new Loaned();
            case "RESERVED" -> new Reserved();
            default -> new Unavailable(s);
        };
    }

    static final Events events = new Events();

    static {
        events.observers.add((c, u, m) -> exec(c, "INSERT INTO notifications(user_id,message) VALUES(?,?)", u, m));
    }

    static PreparedStatement ps(Connection c, String s, Object... a) throws Exception {
        PreparedStatement p = c.prepareStatement(s);
        for (int i = 0; i < a.length; i++) p.setObject(i + 1, a[i]);
        return p;
    }

    static void exec(Connection c, String s, Object... a) throws Exception {
        try (var p = ps(c, s, a)) {
            p.executeUpdate();
        }
    }

    static Object val(Connection c, String s, Object... a) throws Exception {
        try (var p = ps(c, s, a); var r = p.executeQuery()) {
            if (!r.next()) throw new IllegalArgumentException("Kayıt bulunamadı");
            return r.getObject(1);
        }
    }

    static int num(Connection c, String s, Object... a) throws Exception {
        return ((Number) val(c, s, a)).intValue();
    }

    static void check(boolean b, String m) {
        if (!b) throw new IllegalArgumentException(m);
    }

    interface Work {
        void run(Connection c) throws Exception;
    }

    static void tx(Work w) throws Exception {
        try (var c = DB.INSTANCE.open()) {
            c.setAutoCommit(false);
            try {
                val(c, "SELECT id FROM settings WHERE id=1 FOR UPDATE");
                w.run(c);
                c.commit();
            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        }
    }

    static String hash(String p, String salt) throws Exception {
        return salt + ":" + Base64.getEncoder().encodeToString(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(new PBEKeySpec(p.toCharArray(), Base64.getDecoder().decode(salt), 120000, 256))
                        .getEncoded());
    }

    static String hash(String p) throws Exception {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return hash(p, Base64.getEncoder().encodeToString(b));
    }

    static User user;
    static JFrame frame;

    static void login() {
        frame.getContentPane().removeAll();
        frame.getContentPane().setLayout(new BorderLayout());

        // Sol Marka ve Tanıtım Paneli
        JPanel brandPanel = new JPanel();
        brandPanel.setBackground(NAV);
        brandPanel.setPreferredSize(new Dimension(420, 0));
        brandPanel.setBorder(new EmptyBorder(42, 38, 38, 38));
        brandPanel.setLayout(new BoxLayout(brandPanel, BoxLayout.Y_AXIS));

        JPanel logoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        logoRow.setOpaque(false);
        logoRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel brandIcon = new JLabel("▣  ");
        brandIcon.setForeground(new Color(148, 184, 255));
        brandIcon.setFont(new Font("Dialog", Font.BOLD, 30));
        JLabel brandName = new JLabel("KİTAPLIK");
        brandName.setForeground(Color.WHITE);
        brandName.setFont(new Font("Dialog", Font.BOLD, 21));
        logoRow.add(brandIcon);
        logoRow.add(brandName);
        brandPanel.add(logoRow);

        JLabel brandSub = new JLabel("Kütüphane Yönetim Sistemi");
        brandSub.setForeground(new Color(166, 178, 199));
        brandSub.setFont(new Font("Dialog", Font.PLAIN, 12));
        brandSub.setBorder(new EmptyBorder(6, 0, 44, 0));
        brandSub.setAlignmentX(Component.LEFT_ALIGNMENT);
        brandPanel.add(brandSub);

        JLabel heroTitle = new JLabel("<html><div style='width:320px; line-height:1.35'>Kütüphane süreçlerinizi tek merkezden yönetin.</div></html>");
        heroTitle.setForeground(Color.WHITE);
        heroTitle.setFont(new Font("Dialog", Font.BOLD, 24));
        heroTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        brandPanel.add(heroTitle);

        JLabel heroDesc = new JLabel("<html><div style='width:325px; line-height:1.5'>Personel ve üye hesaplarınızla kataloğa erişin; ödünç, iade, rezervasyon ve gecikme işlemlerini anlık takip edin.</div></html>");
        heroDesc.setForeground(new Color(181, 193, 214));
        heroDesc.setFont(new Font("Dialog", Font.PLAIN, 13));
        heroDesc.setBorder(new EmptyBorder(16, 0, 0, 0));
        heroDesc.setAlignmentX(Component.LEFT_ALIGNMENT);
        brandPanel.add(heroDesc);

        brandPanel.add(Box.createVerticalGlue());

        JPanel featureBox = new JPanel();
        featureBox.setBackground(NAV_CARD);
        featureBox.setBorder(new EmptyBorder(18, 18, 18, 18));
        featureBox.setLayout(new BoxLayout(featureBox, BoxLayout.Y_AXIS));
        featureBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel featureHeader = new JLabel("Öne Çıkan Modüller");
        featureHeader.setForeground(new Color(148, 184, 255));
        featureHeader.setFont(new Font("Dialog", Font.BOLD, 12));
        featureHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        featureBox.add(featureHeader);
        featureBox.add(Box.createVerticalStrut(10));

        String[] features = {
                "✓   Canlı kitap kataloğu ve raf kopya takibi",
                "✓   Otomatik gecikme cezası ve iade yönetimi",
                "✓   Sıra bazlı rezervasyon ve bildirim sistemi"
        };
        for (String item : features) {
            JLabel lbl = new JLabel(item);
            lbl.setForeground(new Color(219, 226, 239));
            lbl.setFont(new Font("Dialog", Font.PLAIN, 12));
            lbl.setBorder(new EmptyBorder(3, 0, 3, 0));
            lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            featureBox.add(lbl);
        }
        brandPanel.add(featureBox);

        // Sağ Giriş Kartı Alanı
        JPanel rightArea = new JPanel(new GridBagLayout());
        rightArea.setBackground(BG);
        rightArea.setBorder(new EmptyBorder(24, 24, 24, 24));

        JPanel card = new JPanel();
        card.setBackground(Color.WHITE);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(228, 233, 242)),
                new EmptyBorder(34, 38, 32, 38)));
        card.setPreferredSize(new Dimension(430, 505));

        JLabel eyebrow = new JLabel("GÜVENLİ OTURUM AÇMA");
        eyebrow.setForeground(BLUE);
        eyebrow.setFont(new Font("Dialog", Font.BOLD, 10));
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(eyebrow);

        JLabel title = new JLabel("Hoş Geldiniz");
        title.setForeground(TEXT);
        title.setFont(new Font("Dialog", Font.BOLD, 25));
        title.setBorder(new EmptyBorder(6, 0, 4, 0));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);

        JLabel subtitle = new JLabel("Devam etmek için hesap bilgilerinizi girin.");
        subtitle.setForeground(MUTED);
        subtitle.setFont(new Font("Dialog", Font.PLAIN, 12));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(subtitle);
        card.add(Box.createVerticalStrut(16));

        // Kart İçi Hata / Bilgi Mesajı Alanı
        JLabel statusBanner = new JLabel();
        statusBanner.setOpaque(true);
        statusBanner.setFont(new Font("Dialog", Font.PLAIN, 12));
        statusBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        statusBanner.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusBanner.setVisible(false);
        card.add(statusBanner);
        card.add(Box.createVerticalStrut(10));

        JLabel userLabel = new JLabel("Kullanıcı adı, e-posta veya ID");
        userLabel.setForeground(TEXT);
        userLabel.setFont(new Font("Dialog", Font.BOLD, 12));
        userLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(userLabel);
        card.add(Box.createVerticalStrut(6));

        JTextField userField = new JTextField();
        styleInput(userField);
        userField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        userField.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(userField);
        card.add(Box.createVerticalStrut(16));

        JLabel passLabel = new JLabel("Şifre");
        passLabel.setForeground(TEXT);
        passLabel.setFont(new Font("Dialog", Font.BOLD, 12));
        passLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(passLabel);
        card.add(Box.createVerticalStrut(6));

        JPanel passRow = new JPanel(new BorderLayout(6, 0));
        passRow.setOpaque(false);
        passRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        passRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPasswordField passField = new JPasswordField();
        styleInput(passField);
        char defaultEcho = passField.getEchoChar();

        JToggleButton togglePassBtn = new JToggleButton("Göster");
        togglePassBtn.setFont(new Font("Dialog", Font.BOLD, 11));
        togglePassBtn.setForeground(MUTED);
        togglePassBtn.setBackground(new Color(248, 250, 253));
        togglePassBtn.setFocusPainted(false);
        togglePassBtn.setPreferredSize(new Dimension(74, 40));
        togglePassBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        togglePassBtn.setBorder(BorderFactory.createLineBorder(BORDER_DEFAULT));
        togglePassBtn.addActionListener(e -> {
            if (togglePassBtn.isSelected()) {
                passField.setEchoChar((char) 0);
                togglePassBtn.setText("Gizle");
            } else {
                passField.setEchoChar(defaultEcho);
                togglePassBtn.setText("Göster");
            }
        });

        passRow.add(passField, BorderLayout.CENTER);
        passRow.add(togglePassBtn, BorderLayout.EAST);
        card.add(passRow);
        card.add(Box.createVerticalStrut(24));

        JButton loginBtn = new JButton("Giriş Yap  →");
        loginBtn.setForeground(Color.WHITE);
        loginBtn.setBackground(BLUE);
        loginBtn.setFont(new Font("Dialog", Font.BOLD, 13));
        loginBtn.setFocusPainted(false);
        loginBtn.setBorder(new EmptyBorder(12, 16, 12, 16));
        loginBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loginBtn.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                loginBtn.setBackground(BLUE_DARK);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                loginBtn.setBackground(BLUE);
            }
        });
        card.add(loginBtn);
        card.add(Box.createVerticalStrut(18));

        JSeparator sep = new JSeparator();
        sep.setForeground(new Color(235, 239, 246));
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(sep);
        card.add(Box.createVerticalStrut(14));

        JPanel registerRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        registerRow.setOpaque(false);
        registerRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        registerRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel noAccountLbl = new JLabel("Henüz üye hesabınız yok mu?");
        noAccountLbl.setForeground(MUTED);
        noAccountLbl.setFont(new Font("Dialog", Font.PLAIN, 12));

        JButton registerBtn = new JButton("Yeni Üye Kaydı");
        registerBtn.setForeground(BLUE);
        registerBtn.setBackground(Color.WHITE);
        registerBtn.setFont(new Font("Dialog", Font.BOLD, 12));
        registerBtn.setFocusPainted(false);
        registerBtn.setBorder(new EmptyBorder(4, 6, 4, 6));
        registerBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        registerRow.add(noAccountLbl);
        registerRow.add(registerBtn);
        card.add(registerRow);

        Runnable doLogin = () -> {
            String identifier = userField.getText().trim();
            String password = new String(passField.getPassword()).trim();

            if (identifier.isEmpty() || password.isEmpty()) {
                showBanner(statusBanner, "Lütfen kullanıcı adı ve şifre alanlarını doldurun.", true);
                return;
            }

            try (var c = DB.INSTANCE.open();
                 var p = ps(c, "SELECT * FROM users WHERE active=1 AND (username=? OR email=? OR CAST(id AS CHAR)=?)",
                         identifier, identifier, identifier);
                 var r = p.executeQuery()) {

                check(r.next(), "Kullanıcı adı veya şifre hatalı ya da hesap pasif.");
                String h = r.getString("password");
                check(MessageDigest.isEqual(h.getBytes(), hash(password, h.split(":")[0]).getBytes()),
                        "Kullanıcı adı veya şifre hatalı.");
                user = UserFactory.create(r.getInt("id"), r.getString("role"));
            } catch (Exception ex) {
                showBanner(statusBanner, ex.getMessage(), true);
                passField.setText("");
                passField.requestFocusInWindow();
                return;
            }

            frame.dispose();
            new LibraryDashboard(new JdbcLibraryGateway()).setVisible(true);
        };

        loginBtn.addActionListener(e -> doLogin.run());
        userField.addActionListener(e -> passField.requestFocusInWindow());
        passField.addActionListener(e -> doLogin.run());
        registerBtn.addActionListener(e -> showSelfRegisterDialog(userField, passField, statusBanner));

        rightArea.add(card);
        frame.add(brandPanel, BorderLayout.WEST);
        frame.add(rightArea, BorderLayout.CENTER);
        frame.revalidate();
        frame.repaint();

        SwingUtilities.invokeLater(userField::requestFocusInWindow);
    }

    private static void showSelfRegisterDialog(JTextField userField, JPasswordField passField, JLabel statusBanner) {
        JTextField username = new JTextField();
        JTextField name = new JTextField();
        JTextField email = new JTextField();
        JTextField phone = new JTextField();
        JPasswordField password = new JPasswordField();

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setPreferredSize(new Dimension(360, 175));
        form.add(new JLabel("Kullanıcı adı:"));
        form.add(username);
        form.add(new JLabel("Ad soyad:"));
        form.add(name);
        form.add(new JLabel("E-posta:"));
        form.add(email);
        form.add(new JLabel("Telefon (isteğe bağlı):"));
        form.add(phone);
        form.add(new JLabel("Şifre (en az 4 karakter):"));
        form.add(password);

        Object[] options = {"Üyeliği Tamamla", "Vazgeç"};
        int result = JOptionPane.showOptionDialog(
                frame,
                form,
                "Yeni Üye Kaydı",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (result != 0) return;

        String u = username.getText().trim();
        String n = name.getText().trim();
        String em = email.getText().trim();
        String ph = phone.getText().trim();
        String pw = new String(password.getPassword()).trim();

        if (u.isEmpty() || n.isEmpty() || em.isEmpty() || pw.length() < 4) {
            JOptionPane.showMessageDialog(frame,
                    "Kullanıcı adı, ad soyad, e-posta ve en az 4 karakterli şifre zorunludur.",
                    "Eksik Bilgi", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            String hashed = hash(pw);
            tx(c -> exec(c,
                    "INSERT INTO users(username, name, email, phone, password, role, active) VALUES(?, ?, ?, ?, ?, 'MEMBER', TRUE)",
                    u, n, em, ph.isEmpty() ? null : ph, hashed));
            userField.setText(u);
            passField.setText("");
            showBanner(statusBanner, "Üye kaydınız oluşturuldu. Şifrenizi girerek oturum açabilirsiniz.", false);
            passField.requestFocusInWindow();
        } catch (SQLIntegrityConstraintViolationException dup) {
            JOptionPane.showMessageDialog(frame,
                    "Bu kullanıcı adı veya e-posta adresi zaten kayıtlı.",
                    "Kayıt Hatası", JOptionPane.ERROR_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame,
                    "Kayıt oluşturulamadı: " + ex.getMessage(),
                    "Kayıt Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void styleInput(JTextField field) {
        field.setFont(new Font("Dialog", Font.PLAIN, 13));
        field.setForeground(TEXT);
        Border normal = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_DEFAULT),
                new EmptyBorder(0, 12, 0, 12));
        Border focused = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BLUE, 2),
                new EmptyBorder(0, 11, 0, 11));
        field.setBorder(normal);
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                field.setBorder(focused);
            }

            @Override
            public void focusLost(FocusEvent e) {
                field.setBorder(normal);
            }
        });
    }

    private static void showBanner(JLabel banner, String message, boolean isError) {
        banner.setText("<html><div style='width:315px'>" + message + "</div></html>");
        if (isError) {
            banner.setBackground(new Color(253, 237, 239));
            banner.setForeground(new Color(180, 45, 58));
            banner.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(245, 206, 211)),
                    new EmptyBorder(8, 10, 8, 10)));
        } else {
            banner.setBackground(new Color(225, 245, 236));
            banner.setForeground(new Color(24, 112, 76));
            banner.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(187, 230, 211)),
                    new EmptyBorder(8, 10, 8, 10)));
        }
        banner.setVisible(true);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("init")) {
            String p = System.getenv("LIB_ADMIN_PASSWORD");
            check(p != null && p.length() >= 8, "LIB_ADMIN_PASSWORD en az 8 karakter");
            tx(c -> {
                if (num(c, "SELECT COUNT(*) FROM users WHERE role='STAFF'") == 0)
                    exec(c, "INSERT INTO users(username,email,name,password,role) VALUES('admin','admin@example.test','Personel',?,'STAFF')", hash(p));
            });
            return;
        }
        SwingUtilities.invokeLater(() -> {
            frame = new JFrame("Kitaplık | Kütüphane Yönetim Sistemi");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(960, 620));
            frame.setSize(1080, 660);
            frame.setLocationRelativeTo(null);
            login();
            frame.setVisible(true);
        });
    }
}