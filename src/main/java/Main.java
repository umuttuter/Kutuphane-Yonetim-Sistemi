import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.sql.*;
import java.util.*;
import java.math.BigDecimal;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Main {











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
        return salt + ":" + Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(p.toCharArray(), Base64.getDecoder().decode(salt), 120000, 256)).getEncoded());
    }

    static String hash(String p) throws Exception {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return hash(p, Base64.getEncoder().encodeToString(b));
    }



    static User user;
    static JFrame frame;
    static JPanel buttons;
    static JTable table = new JTable();
    static String query;
    static Object[] params;

    static void show(String s, Object... a) throws Exception {
        query = s;
        params = a;
        try (var c = DB.INSTANCE.open(); var p = ps(c, s, a); var r = p.executeQuery()) {
            var m = new DefaultTableModel() {
                public boolean isCellEditable(int r, int c) {
                    return false;
                }
            };
            for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) m.addColumn(r.getMetaData().getColumnLabel(i));
            while (r.next()) {
                Object[] row = new Object[m.getColumnCount()];
                for (int i = 0; i < row.length; i++) row[i] = r.getObject(i + 1);
                m.addRow(row);
            }
            table.setModel(m);
        }
    }

    interface Action {
        void run() throws Exception;
    }

    static void button(String n, Action a) {
        JButton b = new JButton(n);
        buttons.add(b);
        b.addActionListener(e -> {
            try {
                a.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "İşlem", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    static String[] ask(String... labels) {
        JPanel p = new JPanel(new GridLayout(0, 2, 5, 5));
        JTextField[] f = new JTextField[labels.length];
        for (int i = 0; i < labels.length; i++) {
            p.add(new JLabel(labels[i]));
            f[i] = labels[i].equals("Şifre") ? new JPasswordField() : new JTextField();
            p.add(f[i]);
        }
        check(JOptionPane.showConfirmDialog(frame, p, "Bilgiler", JOptionPane.OK_CANCEL_OPTION) == 0, "İşlem iptal edildi");
        String[] a = new String[f.length];
        for (int i = 0; i < a.length; i++) {
            a[i] = f[i].getText().trim();
            check(!a[i].isEmpty(), "Boş alan: " + labels[i]);
        }
        return a;
    }

    static int id(String label) {
        return Integer.parseInt(ask(label)[0]);
    }

    static void change(String s, Object... a) throws Exception {
        tx(c -> exec(c, s, a));
        JOptionPane.showMessageDialog(frame, "Kaydedildi");
        if (query != null) show(query, params);
    }

    static void catalog() throws Exception {
        String k = "%" + ask("Arama (tümü için %)")[0] + "%";
        show("SELECT b.*,COUNT(c.id) toplam,SUM(CASE WHEN c.status='LOANED' THEN 1 ELSE 0 END) oduncte,SUM(CASE WHEN c.status='AVAILABLE' THEN 1 ELSE 0 END) uygun,GROUP_CONCAT(DISTINCT c.shelf) raf FROM books b LEFT JOIN copies c ON c.book_id=b.id WHERE b.title LIKE ? OR b.author LIKE ? OR b.isbn LIKE ? OR b.category LIKE ? GROUP BY b.id", k, k, k, k);
    }

    static String loanQuery = "SELECT l.*,b.title,CASE WHEN returned IS NULL THEN GREATEST(DATEDIFF(CURRENT_DATE,due),0)*daily_rate ELSE fine END guncel_ceza FROM loans l JOIN copies c ON c.id=l.copy_id JOIN books b ON b.id=c.book_id";

    static void dashboard() {
        frame.getContentPane().removeAll();
        buttons = new JPanel(new GridLayout(0, 3, 5, 5));
        frame.add(buttons, BorderLayout.NORTH);
        frame.add(new JScrollPane(table));
        button("Kitap ara", Main::catalog);
        button("Profil", () -> show("SELECT id,username,name,email,phone FROM users WHERE id=?", user.id));
        button("İletişim güncelle", () -> {
            var a = ask("E-posta", "Telefon");
            change("UPDATE users SET email=?,phone=? WHERE id=?", a[0], a[1], user.id);
        });
        button("Bildirimler", () -> show("SELECT * FROM notifications WHERE user_id=?", user.id));
        if (user.staff()) {
            button("Üye ara", () -> {
                String k = "%" + ask("Ad, kullanıcı adı, e-posta veya ID")[0] + "%";
                show("SELECT id,username,name,email,phone,active FROM users WHERE role='MEMBER' AND (name LIKE ? OR username LIKE ? OR email LIKE ? OR CAST(id AS CHAR) LIKE ?)", k, k, k, k);
            });
            button("Üye ekle", () -> {
                var a = ask("Kullanıcı adı", "Ad soyad", "E-posta", "Telefon", "Şifre");
                change("INSERT INTO users(username,name,email,phone,password,role) VALUES(?,?,?,?,?,'MEMBER')", a[0], a[1], a[2], a[3], hash(a[4]));
            });
            button("Üye aktif/pasif", () -> {
                var a = ask("Üye ID", "Aktif (1/0)");
                check(a[1].matches("[01]"), "1 veya 0");
                change("UPDATE users SET active=? WHERE id=? AND role='MEMBER'", Integer.parseInt(a[1]), Integer.parseInt(a[0]));
            });
            button("Üye ödünç geçmişi", () -> show(loanQuery + " WHERE l.user_id=?", id("Üye ID")));
            button("Kitap ekle", () -> {
                var a = ask("Başlık", "Yazar", "ISBN", "Kategori", "Yayınevi", "Yıl", "Açıklama");
                change("INSERT INTO books(title,author,isbn,category,publisher,year,description) VALUES(?,?,?,?,?,?,?)", a[0], a[1], a[2], a[3], a[4], Integer.parseInt(a[5]), a[6]);
            });
            button("Kitap güncelle", () -> {
                var a = ask("Kitap ID", "Başlık", "Yazar", "ISBN", "Kategori", "Yayınevi", "Yıl", "Açıklama");
                change("UPDATE books SET title=?,author=?,isbn=?,category=?,publisher=?,year=?,description=? WHERE id=?", a[1], a[2], a[3], a[4], a[5], Integer.parseInt(a[6]), a[7], Integer.parseInt(a[0]));
            });
            button("Kitap sil", () -> change("DELETE FROM books WHERE id=?", id("Kitap ID")));
            button("Envanter", () -> show("SELECT c.*,b.title FROM copies c JOIN books b ON b.id=c.book_id"));
            button("Kopya ekle", () -> {
                var a = ask("Kitap ID", "Raf");
                change("INSERT INTO copies(book_id,shelf) VALUES(?,?)", Integer.parseInt(a[0]), a[1]);
            });
            button("Kopya durum değiştir", () -> {
                var a = ask("Kopya ID", "AVAILABLE / LOST / DAMAGED");
                check(Set.of("AVAILABLE", "LOST", "DAMAGED").contains(a[1]), "Geçersiz durum");
                change("UPDATE copies SET status=? WHERE id=? AND status IN ('AVAILABLE','LOST','DAMAGED')", a[1], Integer.parseInt(a[0]));
            });
            button("Ödünç ver", () -> {
                var a = ask("Üye ID", "Kopya ID");
                new LoanFacade(user).lend(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
                show(loanQuery);
            });
            button("İade al", () -> {
                new LoanFacade(user).back(id("Ödünç ID"));
                show(loanQuery);
            });
            button("Tüm ödünçler", () -> show(loanQuery));
            button("Rezervasyonlar", () -> show("SELECT * FROM reservations ORDER BY id"));
            button("Kopya ayır", () -> {
                int copy = id("Kopya ID");
                tx(c -> {
                    int book = num(c, "SELECT book_id FROM copies WHERE id=?", copy);
                    int r = num(c, "SELECT id FROM reservations WHERE book_id=? AND status='WAITING' ORDER BY id LIMIT 1", book);
                    exec(c, "UPDATE copies SET status=? WHERE id=?", state((String) val(c, "SELECT status FROM copies WHERE id=?", copy)).reserve(), copy);
                    exec(c, "UPDATE reservations SET copy_id=?,status='READY' WHERE id=?", copy, r);
                    events.publish(c, num(c, "SELECT user_id FROM reservations WHERE id=?", r), "Rezervasyon hazır");
                });
                show("SELECT * FROM reservations");
            });
            button("Ayarlar", () -> show("SELECT * FROM settings"));
            button("Ayar değiştir", () -> {
                var a = ask("Azami kitap", "Süre (gün)", "Günlük ceza");
                int m = Integer.parseInt(a[0]), d = Integer.parseInt(a[1]);
                BigDecimal r = new BigDecimal(a[2]);
                check(m > 0 && d > 0 && r.signum() >= 0, "Geçersiz ayar");
                change("UPDATE settings SET max_books=?,loan_days=?,daily_rate=? WHERE id=1", m, d, r);
            });
        } else {
            button("Ödünçlerim ve geçmiş", () -> show(loanQuery + " WHERE l.user_id=?", user.id));
            button("Rezervasyonlarım", () -> show("SELECT * FROM reservations WHERE user_id=?", user.id));
            button("Rezervasyon oluştur", () -> {
                int b = id("Kitap ID");
                tx(c -> {
                    check(num(c, "SELECT COUNT(*) FROM reservations WHERE user_id=? AND book_id=? AND status IN ('WAITING','READY')", user.id, b) == 0, "Zaten rezervasyon var");
                    exec(c, "INSERT INTO reservations(user_id,book_id) VALUES(?,?)", user.id, b);
                });
                show("SELECT * FROM reservations WHERE user_id=?", user.id);
            });
        }
        button("Rezervasyon iptal", () -> {
            int r = id("Rezervasyon ID");
            tx(c -> {
                String filter = user.staff() ? "" : " AND user_id=" + user.id;
                String s = (String) val(c, "SELECT status FROM reservations WHERE id=?" + filter, r);
                check(Set.of("WAITING", "READY").contains(s), "İptal edilemez");
                if (s.equals("READY")) {
                    int cp = num(c, "SELECT copy_id FROM reservations WHERE id=?", r);
                    exec(c, "UPDATE copies SET status=? WHERE id=?", state((String) val(c, "SELECT status FROM copies WHERE id=?", cp)).cancel(), cp);
                }
                exec(c, "UPDATE reservations SET status='CANCELLED' WHERE id=?", r);
            });
            show("SELECT * FROM reservations" + (user.staff() ? "" : " WHERE user_id=" + user.id));
        });
        button("Çıkış", () -> {
            user = null;
            query = null;
            params = null;
            table.setModel(new DefaultTableModel());
            login();
        });
        frame.revalidate();
        frame.repaint();
    }

    static void login() {
        frame.getContentPane().removeAll();
        buttons = new JPanel();
        frame.add(buttons, BorderLayout.CENTER);
        button("Giriş yap", () -> {
            var a = ask("Kullanıcı adı / e-posta / ID", "Şifre");
            try (var c = DB.INSTANCE.open(); var p = ps(c, "SELECT * FROM users WHERE active=1 AND (username=? OR email=? OR CAST(id AS CHAR)=?)", a[0], a[0], a[0]); var r = p.executeQuery()) {
                check(r.next(), "Giriş başarısız");
                String h = r.getString("password");
                check(MessageDigest.isEqual(h.getBytes(), hash(a[1], h.split(":")[0]).getBytes()), "Giriş başarısız");
                user = UserFactory.create(r.getInt("id"), r.getString("role"));
            }
            dashboard();
        });
        frame.revalidate();
        frame.repaint();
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
            frame = new JFrame("Kütüphane Yönetim Sistemi");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(1100, 700);
            frame.setLocationRelativeTo(null);
            login();
            frame.setVisible(true);
        });
    }
}
