package ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LibraryDashboard extends JFrame {
    private static final Color BG = new Color(245, 247, 251);
    private static final Color NAV = new Color(22, 33, 55);
    private static final Color NAV_SELECTED = new Color(46, 91, 170);
    private static final Color TEXT = new Color(35, 45, 65);
    private static final Color MUTED = new Color(112, 124, 145);
    private static final Color BLUE = new Color(57, 104, 210);
    private static final Color GREEN = new Color(34, 150, 104);
    private static final Color ORANGE = new Color(222, 142, 47);
    private static final Color PURPLE = new Color(133, 91, 205);
    private static final Color RED = new Color(198, 62, 74);

    private record BookRecord(int id, String isbn, String title, String author, String category, String status) {
        @Override
        public String toString() {
            return "#" + id + " — " + title + " (" + author + ")";
        }
    }

    private record MemberRecord(int id, String username, String name, String email, String phone) {
        @Override
        public String toString() {
            return "#" + id + " — " + name + " (@" + username + ")";
        }
    }

    private final LibraryGateway gateway;
    private final JLabel totalBooksVal = new JLabel("0");
    private final JLabel totalMembersVal = new JLabel("0");
    private final JLabel activeLoansVal = new JLabel("0");
    private final JLabel overdueLoansVal = new JLabel("0");
    private final JLabel pendingResBadge = new JLabel();

    private final JPanel content = new JPanel(new BorderLayout(0, 18));
    private final CardLayout pageLayout = new CardLayout();
    private final JPanel pages = new JPanel(pageLayout);
    private final JTextField searchField = new JTextField(22);

    private final DefaultTableModel bookModel = createReadOnlyModel(
            "Kitap ID", "ISBN / Kod", "Kitap adı", "Yazar", "Kategori", "Durum & Müsait Kopyalar");
    private final DefaultTableModel memberModel = createReadOnlyModel(
            "Kullanıcı ID", "Kullanıcı adı", "Ad soyad", "E-posta", "Telefon", "Yetki (Rol)", "Durum");
    private final DefaultTableModel loanModel = createReadOnlyModel(
            "Ödünç ID", "Üye", "Kitap", "Kopya ID", "Alış tarihi", "Son teslim", "İade durumu", "Güncel ceza");
    private final DefaultTableModel reservationModel;
    private final DefaultTableModel notificationModel = createReadOnlyModel(
            "Bildirim ID", "Kullanıcı", "Mesaj");

    private final JTable bookTable = new JTable(bookModel);
    private final JTable memberTable = new JTable(memberModel);
    private final JTable loanTable = new JTable(loanModel);
    private final JTable reservationTable;
    private final JTable notificationTable = new JTable(notificationModel);

    private final List<JButton> navButtons = new ArrayList<>();

    public LibraryDashboard(LibraryGateway gateway) {
        super(gateway.isStaff() ? "Kitaplık | Yönetim Paneli" : "Kitaplık | Üye Paneli");
        this.gateway = gateway;

        if (gateway.isStaff()) {
            this.reservationModel = new DefaultTableModel(
                    new String[]{"Rezervasyon ID", "Üye", "Kitap", "Ayrılan kopya", "Durum", "Onay / İşlem"}, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    if (column != 5) return false;
                    Object val = getValueAt(row, 5);
                    return val != null && !"NONE".equals(val.toString());
                }
            };
        } else {
            this.reservationModel = createReadOnlyModel(
                    "Rezervasyon ID", "Üye", "Kitap", "Ayrılan kopya", "Durum");
        }
        this.reservationTable = new JTable(reservationModel);
        this.reservationTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1160, 740));
        setSize(1340, 840);
        setLocationRelativeTo(null);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(buildSidebar(), BorderLayout.WEST);
        getContentPane().add(buildMainArea(), BorderLayout.CENTER);

        pages.add(buildDashboardPage(), "dashboard");
        pages.add(buildBooksPage(), "books");
        if (gateway.isStaff()) {
            pages.add(buildMembersPage(), "members");
        }
        pages.add(buildLoansPage(), "loans");
        pages.add(buildReservationsPage(), "reservations");
        pages.add(buildNotificationsPage(), "notifications");

        showPage("dashboard", 0);
        refreshAllData();
    }

    private static DefaultTableModel createReadOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void refreshAllData() {
        try {
            if (reservationTable.isEditing() && reservationTable.getCellEditor() != null) {
                reservationTable.getCellEditor().stopCellEditing();
            }

            LibraryGateway.DashboardStats stats = gateway.getDashboardStats();
            totalBooksVal.setText(String.valueOf(stats.totalBooks()));
            totalMembersVal.setText(String.valueOf(stats.totalMembers()));
            activeLoansVal.setText(String.valueOf(stats.activeLoans()));
            overdueLoansVal.setText(String.valueOf(stats.overdueLoans()));

            fillModel(bookModel, gateway.getAllBooks());
            if (gateway.isStaff()) {
                fillModel(memberModel, gateway.getAllMembers());
            }
            fillModel(loanModel, gateway.getAllLoans());
            fillModel(reservationModel, gateway.getAllReservations());
            fillModel(notificationModel, gateway.getAllNotifications());

            if (gateway.isStaff()) {
                int pendingCount = 0;
                for (int i = 0; i < reservationModel.getRowCount(); i++) {
                    if ("APPROVE_REJECT".equals(String.valueOf(reservationModel.getValueAt(i, 5)))) {
                        pendingCount++;
                    }
                }
                if (pendingCount > 0) {
                    pendingResBadge.setText("  ⏳ Onay Bekleyen Talep: " + pendingCount + "  ");
                    pendingResBadge.setBackground(new Color(254, 243, 199));
                    pendingResBadge.setForeground(new Color(161, 98, 7));
                    pendingResBadge.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(253, 224, 138)),
                            new EmptyBorder(8, 10, 8, 10)));
                } else {
                    pendingResBadge.setText("  ✓ Bekleyen Talep Yok  ");
                    pendingResBadge.setBackground(new Color(225, 245, 236));
                    pendingResBadge.setForeground(GREEN);
                    pendingResBadge.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(187, 230, 211)),
                            new EmptyBorder(8, 10, 8, 10)));
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Veritabanı verileri yüklenemedi:\n" + ex.getMessage(),
                    "Bağlantı Hatası", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fillModel(DefaultTableModel model, List<Object[]> rows) {
        model.setRowCount(0);
        for (Object[] row : rows) {
            model.addRow(row);
        }
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setBackground(NAV);
        sidebar.setPreferredSize(new Dimension(245, 0));
        sidebar.setBorder(new EmptyBorder(24, 17, 20, 17));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        JLabel brandIcon = new JLabel("▣");
        brandIcon.setForeground(new Color(148, 184, 255));
        brandIcon.setFont(new Font("Dialog", Font.BOLD, 30));
        JLabel brand = new JLabel("  KİTAPLIK");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("Dialog", Font.BOLD, 19));
        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        brandRow.add(brandIcon);
        brandRow.add(brand);
        sidebar.add(brandRow);

        JLabel sub = new JLabel("  Kütüphane yönetim sistemi");
        sub.setForeground(new Color(166, 178, 199));
        sub.setFont(new Font("Dialog", Font.PLAIN, 11));
        sub.setBorder(new EmptyBorder(4, 0, 28, 0));
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(sub);

        JLabel menu = new JLabel("  ÇALIŞMA ALANI");
        menu.setForeground(new Color(131, 148, 174));
        menu.setFont(new Font("Dialog", Font.BOLD, 10));
        menu.setBorder(new EmptyBorder(0, 0, 10, 0));
        menu.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(menu);

        addNav(sidebar, "▦   Genel Bakış", "dashboard");
        addNav(sidebar, "▤   Kitaplar", "books");
        if (gateway.isStaff()) {
            addNav(sidebar, "♙   Üyeler / Yetkiler", "members");
        }
        addNav(sidebar, gateway.isStaff() ? "⇄   Ödünç / İade" : "⇄   Ödünç Geçmişim", "loans");
        addNav(sidebar, gateway.isStaff() ? "☆   Rezervasyonlar" : "☆   Rezervasyonlarım", "reservations");
        addNav(sidebar, gateway.isStaff() ? "♧   Bildirimler" : "♧   Bildirimlerim", "notifications");

        sidebar.add(Box.createVerticalGlue());
        JPanel help = new JPanel(new BorderLayout(0, 8));
        help.setBackground(new Color(31, 46, 73));
        help.setOpaque(true);
        help.setBorder(new EmptyBorder(14, 14, 14, 14));
        help.setMaximumSize(new Dimension(Integer.MAX_VALUE, 112));
        help.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel helpTitle = new JLabel(gateway.isStaff() ? "Personel Yetkisi" : "Üye Hesabı");
        helpTitle.setForeground(Color.WHITE);
        helpTitle.setFont(new Font("Dialog", Font.BOLD, 12));

        JTextArea helpText = new JTextArea(gateway.isStaff()
                ? "Kitap, kullanıcı yetkileri, ödünç ve rezervasyon taleplerini yönetebilirsiniz."
                : "Kataloğu arayabilir, ödünç geçmişinizi ve rezervasyonlarınızı takip edebilirsiniz.");
        helpText.setForeground(new Color(166, 178, 199));
        helpText.setFont(new Font("Dialog", Font.PLAIN, 11));
        helpText.setLineWrap(true);
        helpText.setWrapStyleWord(true);
        helpText.setEditable(false);
        helpText.setFocusable(false);
        helpText.setOpaque(false);
        helpText.setBorder(BorderFactory.createEmptyBorder());

        help.add(helpTitle, BorderLayout.NORTH);
        help.add(helpText, BorderLayout.CENTER);
        sidebar.add(help);

        sidebar.add(Box.createVerticalStrut(10));
        JButton logoutSideBtn = new JButton("⎋   Çıkış Yap");
        logoutSideBtn.setHorizontalAlignment(SwingConstants.LEFT);
        logoutSideBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        logoutSideBtn.setPreferredSize(new Dimension(210, 42));
        logoutSideBtn.setFont(new Font("Dialog", Font.BOLD, 12));
        logoutSideBtn.setForeground(new Color(255, 205, 210));
        logoutSideBtn.setBackground(new Color(68, 33, 45));
        logoutSideBtn.setBorder(new EmptyBorder(0, 13, 0, 8));
        logoutSideBtn.setFocusPainted(false);
        logoutSideBtn.setOpaque(true);
        logoutSideBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        logoutSideBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoutSideBtn.addActionListener(e -> handleLogout());
        sidebar.add(logoutSideBtn);

        return sidebar;
    }

    private void addNav(JPanel sidebar, String label, String key) {
        JButton button = new JButton(label);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        button.setPreferredSize(new Dimension(210, 44));
        button.setFont(new Font("Dialog", Font.PLAIN, 13));
        button.setForeground(new Color(219, 226, 239));
        button.setBackground(NAV);
        button.setBorder(new EmptyBorder(0, 13, 0, 8));
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(e -> {
            showPage(key, navButtons.indexOf(button));
            refreshAllData();
        });
        navButtons.add(button);
        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(5));
    }

    private JPanel buildMainArea() {
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(BG);
        main.setBorder(new EmptyBorder(22, 26, 24, 26));

        JPanel top = new JPanel(new BorderLayout(16, 0));
        top.setOpaque(false);
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        JLabel eyebrow = new JLabel(gateway.isStaff() ? "KÜTÜPHANE / YÖNETİM" : "KÜTÜPHANE / ÜYE EKRANI");
        eyebrow.setForeground(MUTED);
        eyebrow.setFont(new Font("Dialog", Font.BOLD, 10));
        JLabel title = new JLabel(gateway.isStaff() ? "Yönetim Paneli" : "Kütüphane Kataloğu");
        title.setForeground(TEXT);
        title.setFont(new Font("Dialog", Font.BOLD, 25));
        title.setBorder(new EmptyBorder(4, 0, 0, 0));
        heading.add(eyebrow);
        heading.add(title);
        top.add(heading, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        searchField.setFont(new Font("Dialog", Font.PLAIN, 12));
        searchField.setPreferredSize(new Dimension(220, 38));
        searchField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(224, 229, 238)),
                new EmptyBorder(0, 10, 0, 10)));
        searchField.setToolTipText("Kitap adı, yazar veya kod ara");
        searchField.addActionListener(e -> filterBooks(searchField.getText()));
        JButton search = primaryButton("Ara");
        search.addActionListener(e -> filterBooks(searchField.getText()));
        JButton refresh = secondaryButton("Yenile");
        refresh.addActionListener(e -> refreshAllData());
        right.add(searchField);
        right.add(search);
        right.add(refresh);

        JLabel avatar = new JLabel("  " + gateway.getCurrentUserDisplay() + "  ");
        avatar.setOpaque(true);
        avatar.setBackground(gateway.isStaff() ? new Color(224, 233, 252) : new Color(225, 245, 236));
        avatar.setForeground(gateway.isStaff() ? BLUE : GREEN);
        avatar.setFont(new Font("Dialog", Font.BOLD, 12));
        avatar.setBorder(new EmptyBorder(10, 8, 10, 8));
        right.add(avatar);

        JButton logoutTopBtn = dangerButton("Çıkış Yap");
        logoutTopBtn.addActionListener(e -> handleLogout());
        right.add(logoutTopBtn);

        top.add(right, BorderLayout.EAST);

        content.setOpaque(false);
        content.add(top, BorderLayout.NORTH);
        pages.setOpaque(false);
        content.add(pages, BorderLayout.CENTER);
        main.add(content, BorderLayout.CENTER);
        return main;
    }

    private void handleLogout() {
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Oturumu kapatıp giriş ekranına dönmek istiyor musunuz?",
                "Çıkış Yap",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            gateway.logout();
            setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            dispose();
        } catch (Exception ex) {
            showError("Çıkış yapılırken hata oluştu: " + ex.getMessage());
        }
    }

    private JPanel buildDashboardPage() {
        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setOpaque(false);
        JPanel wrapper = new JPanel(new BorderLayout(0, 18));
        wrapper.setOpaque(false);

        JPanel welcome = new JPanel(new BorderLayout(12, 0));
        welcome.setBackground(new Color(232, 239, 255));
        welcome.setBorder(new EmptyBorder(19, 22, 19, 22));
        JPanel welcomeText = new JPanel();
        welcomeText.setOpaque(false);
        welcomeText.setLayout(new BoxLayout(welcomeText, BoxLayout.Y_AXIS));
        JLabel greeting = new JLabel("Hoş geldiniz 👋");
        greeting.setForeground(new Color(35, 59, 105));
        greeting.setFont(new Font("Dialog", Font.BOLD, 20));
        JLabel desc = new JLabel("Kütüphanenizin güncel durumunu buradan takip edebilirsiniz.");
        desc.setForeground(new Color(77, 98, 138));
        desc.setFont(new Font("Dialog", Font.PLAIN, 12));
        desc.setBorder(new EmptyBorder(7, 0, 0, 0));
        welcomeText.add(greeting);
        welcomeText.add(desc);
        welcome.add(welcomeText, BorderLayout.CENTER);
        JLabel bookEmoji = new JLabel("📚");
        bookEmoji.setFont(new Font("Dialog", Font.PLAIN, 36));
        welcome.add(bookEmoji, BorderLayout.EAST);
        wrapper.add(welcome, BorderLayout.NORTH);

        JPanel middle = new JPanel(new GridLayout(1, 4, 14, 0));
        middle.setOpaque(false);
        middle.add(statCard("Toplam kitap", totalBooksVal, "Katalogdaki kayıtlar", BLUE, "▤"));
        middle.add(statCard("Kayıtlı üye", totalMembersVal, "Aktif üyeler", GREEN, "♙"));
        middle.add(statCard("Ödünçte", activeLoansVal, "Aktif işlemler", PURPLE, "⇄"));
        middle.add(statCard("Geciken", overdueLoansVal, "Kontrol gerekli", ORANGE, "◷"));

        JPanel lower = new JPanel(new BorderLayout(0, 10));
        lower.setOpaque(false);
        JPanel sectionHeader = new JPanel(new BorderLayout());
        sectionHeader.setOpaque(false);
        JLabel recent = new JLabel("Son eklenen kitaplar");
        recent.setFont(new Font("Dialog", Font.BOLD, 17));
        recent.setForeground(TEXT);
        JButton seeAll = flatButton("Tüm kitapları gör  →");
        seeAll.addActionListener(e -> showPage("books", 1));
        sectionHeader.add(recent, BorderLayout.WEST);
        sectionHeader.add(seeAll, BorderLayout.EAST);
        lower.add(sectionHeader, BorderLayout.NORTH);
        lower.add(wrapTable(new JTable(bookModel)), BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 18));
        body.setOpaque(false);
        body.add(middle, BorderLayout.NORTH);
        body.add(lower, BorderLayout.CENTER);
        wrapper.add(body, BorderLayout.CENTER);
        page.add(wrapper, BorderLayout.CENTER);
        return page;
    }

    private JPanel statCard(String label, JLabel number, String note, Color accent, String icon) {
        JPanel card = new JPanel(new BorderLayout(8, 10));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(231, 235, 242)),
                new EmptyBorder(17, 17, 16, 17)));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel name = new JLabel(label);
        name.setForeground(MUTED);
        name.setFont(new Font("Dialog", Font.PLAIN, 12));
        JLabel symbol = new JLabel(icon);
        symbol.setOpaque(true);
        symbol.setBackground(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 28));
        symbol.setForeground(accent);
        symbol.setFont(new Font("Dialog", Font.BOLD, 18));
        symbol.setBorder(new EmptyBorder(5, 9, 5, 9));
        top.add(name, BorderLayout.WEST);
        top.add(symbol, BorderLayout.EAST);

        number.setForeground(TEXT);
        number.setFont(new Font("Dialog", Font.BOLD, 28));

        JLabel detail = new JLabel(note);
        detail.setForeground(accent);
        detail.setFont(new Font("Dialog", Font.PLAIN, 11));
        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.add(number);
        bottom.add(Box.createVerticalStrut(5));
        bottom.add(detail);
        card.add(top, BorderLayout.NORTH);
        card.add(bottom, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildBooksPage() {
        JPanel actions = null;
        if (gateway.isStaff()) {
            actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            actions.setOpaque(false);
            JButton deleteBookBtn = dangerButton("🗑 Kitabı Sil");
            deleteBookBtn.addActionListener(e -> showDeleteBookDialog());
            JButton editBookBtn = secondaryButton("✎ Kitabı Düzenle");
            editBookBtn.addActionListener(e -> showEditBookDialog());
            JButton addCopyBtn = secondaryButton("+ Kopya ekle");
            addCopyBtn.addActionListener(e -> showAddCopyDialog());
            JButton addBookBtn = primaryButton("+ Yeni kitap");
            addBookBtn.addActionListener(e -> showAddBookDialog());
            actions.add(deleteBookBtn);
            actions.add(editBookBtn);
            actions.add(addCopyBtn);
            actions.add(addBookBtn);

            bookTable.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2 && bookTable.getSelectedRow() >= 0) {
                        showEditBookDialog();
                    }
                }
            });
        }

        return buildModulePage(
                "Kitap Kataloğu",
                gateway.isStaff()
                        ? "Kitapları arayın; satır seçip düzenleyin, silin, yeni kitap veya fiziksel kopya ekleyin."
                        : "Kütüphanedeki kitapları ve müsait kopya durumlarını inceleyin.",
                actions,
                bookTable);
    }

    private JPanel buildMembersPage() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton editBtn = secondaryButton("✎ Kullanıcı Düzenle");
        editBtn.addActionListener(e -> showEditMemberDialog());
        JButton roleBtn = secondaryButton("Yetki Değiştir");
        roleBtn.addActionListener(e -> handleChangeMemberRole());
        JButton toggleBtn = secondaryButton("Aktif / Pasif Değiştir");
        toggleBtn.addActionListener(e -> handleToggleMember());
        JButton addBtn = primaryButton("+ Yeni kullanıcı");
        addBtn.addActionListener(e -> showAddMemberDialog());
        actions.add(editBtn);
        actions.add(roleBtn);
        actions.add(toggleBtn);
        actions.add(addBtn);

        memberTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && memberTable.getSelectedRow() >= 0) {
                    showEditMemberDialog();
                }
            }
        });

        return buildModulePage(
                "Üye ve Yetki Yönetimi",
                "Yeni üye veya personel ekleyin; satır seçip bilgileri, yetkileri ve hesap durumlarını düzenleyin.",
                actions,
                memberTable);
    }

    private JPanel buildLoansPage() {
        JPanel actions = null;
        if (gateway.isStaff()) {
            actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            actions.setOpaque(false);
            JButton returnBtn = secondaryButton("✓ İade Al");
            returnBtn.addActionListener(e -> showReturnDialog());
            JButton lendBtn = primaryButton("+ Ödünç Ver");
            lendBtn.addActionListener(e -> showLendDialog());
            actions.add(returnBtn);
            actions.add(lendBtn);
        }

        return buildModulePage(
                gateway.isStaff() ? "Ödünç ve İade İşlemleri" : "Ödünç ve İade Geçmişim",
                gateway.isStaff()
                        ? "Üyelere müsait kopyaları ödünç verin, iadeleri ve gecikme cezalarını yönetin."
                        : "Yalnızca size ait ödünç alınan kitapları, teslim tarihlerini ve gecikme durumlarını görüntüleyin.",
                actions,
                loanTable);
    }

    private JPanel buildReservationsPage() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

        if (gateway.isStaff()) {
            pendingResBadge.setOpaque(true);
            pendingResBadge.setFont(new Font("Dialog", Font.BOLD, 12));
            actions.add(pendingResBadge);
        } else {
            JButton cancelBtn = secondaryButton("Rezervasyonumu İptal Et");
            cancelBtn.addActionListener(e -> showCancelReservationDialog());
            actions.add(cancelBtn);
        }

        JButton createBtn = primaryButton("+ Yeni Rezervasyon");
        createBtn.addActionListener(e -> showCreateReservationDialog());
        actions.add(createBtn);

        JPanel wrapped = wrapTable(reservationTable);
        if (gateway.isStaff()) {
            reservationTable.setRowHeight(42);
            reservationTable.getColumnModel().getColumn(5).setPreferredWidth(135);
            reservationTable.getColumnModel().getColumn(5).setMaxWidth(155);
            reservationTable.getColumnModel().getColumn(5).setCellRenderer(new ReservationActionRenderer());
            reservationTable.getColumnModel().getColumn(5).setCellEditor(new ReservationActionEditor());
        }

        return buildModulePageWithWrappedTable(
                gateway.isStaff() ? "Rezervasyon Talepleri ve Onay" : "Rezervasyonlarım",
                gateway.isStaff()
                        ? "Bekleyen talepleri satırdaki ✓ (Onayla) ve ✗ (Reddet) butonlarıyla tek tıkla yönetin."
                        : "Yalnızca size ait rezervasyonları görüntüleyin, yeni rezervasyon oluşturun veya iptal edin.",
                actions,
                wrapped);
    }

    private JPanel buildNotificationsPage() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton refreshBtn = secondaryButton("Listeyi Yenile");
        refreshBtn.addActionListener(e -> refreshAllData());
        actions.add(refreshBtn);

        return buildModulePage(
                gateway.isStaff() ? "Sistem Bildirimleri" : "Bildirimlerim",
                gateway.isStaff()
                        ? "Tüm kullanıcılara rezervasyon ve ödünç işlemleri sırasında gönderilen otomatik bildirimler."
                        : "Yalnızca size ait rezervasyon ve ödünç işlemleri sırasında gönderilen bildirimler.",
                actions,
                notificationTable);
    }

    private JPanel buildModulePage(String titleText, String subtitleText, JPanel actions, JTable table) {
        return buildModulePageWithWrappedTable(titleText, subtitleText, actions, wrapTable(table));
    }

    private JPanel buildModulePageWithWrappedTable(String titleText, String subtitleText, JPanel actions, JPanel wrappedTable) {
        JPanel page = new JPanel(new BorderLayout(0, 14));
        page.setOpaque(false);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JLabel title = new JLabel(titleText);
        title.setFont(new Font("Dialog", Font.BOLD, 19));
        title.setForeground(TEXT);
        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(new Font("Dialog", Font.PLAIN, 12));
        subtitle.setForeground(MUTED);

        JPanel labels = new JPanel();
        labels.setOpaque(false);
        labels.setLayout(new BoxLayout(labels, BoxLayout.Y_AXIS));
        labels.add(title);
        labels.add(Box.createVerticalStrut(5));
        labels.add(subtitle);

        header.add(labels, BorderLayout.WEST);
        if (actions != null) {
            header.add(actions, BorderLayout.EAST);
        }
        page.add(header, BorderLayout.NORTH);
        page.add(wrappedTable, BorderLayout.CENTER);
        return page;
    }

    private JPanel wrapTable(JTable table) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(231, 235, 242)),
                new EmptyBorder(12, 12, 12, 12)));
        if (table.getRowHeight() < 37) {
            table.setRowHeight(37);
        }
        table.setFont(new Font("Dialog", Font.PLAIN, 12));
        table.setForeground(TEXT);
        table.setGridColor(new Color(238, 241, 246));
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(230, 238, 255));
        table.setSelectionForeground(TEXT);
        table.getTableHeader().setFont(new Font("Dialog", Font.BOLD, 11));
        table.getTableHeader().setForeground(MUTED);
        table.getTableHeader().setBackground(new Color(248, 250, 253));
        table.getTableHeader().setPreferredSize(new Dimension(0, 38));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private void showPage(String key, int selectedIndex) {
        pageLayout.show(pages, key);
        for (int i = 0; i < navButtons.size(); i++) {
            JButton b = navButtons.get(i);
            boolean selected = i == selectedIndex;
            b.setBackground(selected ? NAV_SELECTED : NAV);
            b.setForeground(selected ? Color.WHITE : new Color(219, 226, 239));
        }
    }

    private void filterBooks(String query) {
        try {
            String q = query == null ? "" : query.trim();
            List<Object[]> results = q.isEmpty() ? gateway.getAllBooks() : gateway.searchBooks(q);
            fillModel(bookModel, results);
        } catch (Exception ex) {
            showError("Arama sırasında hata oluştu: " + ex.getMessage());
        }
    }

    private List<BookRecord> loadBookRecords() throws Exception {
        List<Object[]> rawBooks = gateway.getAllBooks();
        List<BookRecord> records = new ArrayList<>();
        for (Object[] row : rawBooks) {
            int id = Integer.parseInt(row[0].toString());
            String isbn = row[1] == null ? "" : row[1].toString();
            String title = row[2] == null ? "" : row[2].toString();
            String author = row[3] == null ? "" : row[3].toString();
            String category = (row[4] == null || "-".equals(row[4].toString())) ? "" : row[4].toString();
            String status = row[5] == null ? "-" : row[5].toString();
            records.add(new BookRecord(id, isbn, title, author, category, status));
        }
        return records;
    }

    private void showAddBookDialog() {
        JTextField code = new JTextField();
        JTextField title = new JTextField();
        JTextField author = new JTextField();
        JTextField category = new JTextField();
        JPanel form = createForm("ISBN / Kod:", code, "Kitap adı:", title, "Yazar:", author, "Kategori:", category);

        if (JOptionPane.showConfirmDialog(this, form, "Yeni kitap ekle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (code.getText().isBlank() || title.getText().isBlank() || author.getText().isBlank()) {
                showWarning("ISBN, kitap adı ve yazar alanları zorunludur.");
                return;
            }
            try {
                gateway.addBook(code.getText().trim(), title.getText().trim(), author.getText().trim(), category.getText().trim());
                refreshAllData();
                showInfo("Kitap ve ilk kopyası veritabanına kaydedildi.");
            } catch (Exception ex) {
                showError("Kayıt başarısız: " + ex.getMessage());
            }
        }
    }

    private void showEditBookDialog() {
        List<BookRecord> records;
        try {
            records = loadBookRecords();
        } catch (Exception ex) {
            showError("Kitap listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (records.isEmpty()) {
            showWarning("Katalogda düzenlenecek kayıtlı kitap bulunmuyor.");
            return;
        }

        int preselectedId = -1;
        int selectedRow = bookTable.getSelectedRow();
        if (selectedRow >= 0) {
            try {
                preselectedId = Integer.parseInt(bookModel.getValueAt(selectedRow, 0).toString());
            } catch (NumberFormatException ignored) {
            }
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(470, 305));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(232, 239, 255));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>✎ Kitap Bilgilerini Düzenle</b><br><span style='color:#4D628A'>Hatalı yazılan ISBN, kitap adı, yazar veya kategori bilgisini güncelleyin.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(35, 59, 105));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel selectLbl = new JLabel("Düzenlenecek Kitap:");
        selectLbl.setFont(new Font("Dialog", Font.BOLD, 12));
        selectLbl.setForeground(TEXT);
        selectLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(selectLbl);
        root.add(Box.createVerticalStrut(4));

        JComboBox<BookRecord> bookCombo = new JComboBox<>(records.toArray(new BookRecord[0]));
        bookCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        bookCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        bookCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (preselectedId != -1) {
            for (BookRecord rec : records) {
                if (rec.id() == preselectedId) {
                    bookCombo.setSelectedItem(rec);
                    break;
                }
            }
        }
        root.add(bookCombo);
        root.add(Box.createVerticalStrut(14));

        JTextField isbnField = new JTextField();
        JTextField titleField = new JTextField();
        JTextField authorField = new JTextField();
        JTextField categoryField = new JTextField();

        JPanel fieldsPanel = createForm(
                "ISBN / Kod:", isbnField,
                "Kitap adı:", titleField,
                "Yazar:", authorField,
                "Kategori:", categoryField);
        fieldsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(fieldsPanel);

        Runnable populateFields = () -> {
            BookRecord selected = (BookRecord) bookCombo.getSelectedItem();
            if (selected == null) return;
            isbnField.setText(selected.isbn());
            titleField.setText(selected.title());
            authorField.setText(selected.author());
            categoryField.setText(selected.category());
        };
        populateFields.run();
        bookCombo.addActionListener(e -> populateFields.run());

        Object[] options = {"Değişiklikleri Kaydet", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Kitap Düzenle",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            BookRecord selected = (BookRecord) bookCombo.getSelectedItem();
            if (selected == null) return;
            if (isbnField.getText().isBlank() || titleField.getText().isBlank() || authorField.getText().isBlank()) {
                showWarning("ISBN / Kod, kitap adı ve yazar alanları boş bırakılamaz.");
                return;
            }
            try {
                gateway.updateBook(
                        selected.id(),
                        isbnField.getText().trim(),
                        titleField.getText().trim(),
                        authorField.getText().trim(),
                        categoryField.getText().trim());
                refreshAllData();
                showInfo("Kitap bilgileri güncellendi (#" + selected.id() + " — " + titleField.getText().trim() + ").");
            } catch (Exception ex) {
                showError("Güncelleme başarısız: " + ex.getMessage());
            }
        }
    }

    private void showDeleteBookDialog() {
        List<BookRecord> records;
        try {
            records = loadBookRecords();
        } catch (Exception ex) {
            showError("Kitap listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (records.isEmpty()) {
            showWarning("Katalogda silinecek kayıtlı kitap bulunmuyor.");
            return;
        }

        int preselectedId = -1;
        int selectedRow = bookTable.getSelectedRow();
        if (selectedRow >= 0) {
            try {
                preselectedId = Integer.parseInt(bookModel.getValueAt(selectedRow, 0).toString());
            } catch (NumberFormatException ignored) {
            }
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(480, 275));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(253, 237, 239));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>🗑 Kitap Kaydını Sil</b><br><span style='color:#7D343C'>Bu işlem geri alınamaz. Ödünçte kopyası veya aktif rezervasyonu olan kitaplar silinemez.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(148, 36, 48));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel selectLbl = new JLabel("Silinecek Kitap:");
        selectLbl.setFont(new Font("Dialog", Font.BOLD, 12));
        selectLbl.setForeground(TEXT);
        selectLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(selectLbl);
        root.add(Box.createVerticalStrut(5));

        JComboBox<BookRecord> bookCombo = new JComboBox<>(records.toArray(new BookRecord[0]));
        bookCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        bookCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        bookCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (preselectedId != -1) {
            for (BookRecord rec : records) {
                if (rec.id() == preselectedId) {
                    bookCombo.setSelectedItem(rec);
                    break;
                }
            }
        }
        root.add(bookCombo);
        root.add(Box.createVerticalStrut(14));

        JPanel summaryCard = new JPanel();
        summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
        summaryCard.setBackground(new Color(248, 250, 253));
        summaryCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(10, 12, 10, 12)));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel summaryHeader = new JLabel("Silinecek Kayıt Özeti");
        summaryHeader.setFont(new Font("Dialog", Font.BOLD, 11));
        summaryHeader.setForeground(RED);
        JLabel line1Label = new JLabel();
        line1Label.setFont(new Font("Dialog", Font.PLAIN, 11));
        line1Label.setForeground(TEXT);
        JLabel line2Label = new JLabel();
        line2Label.setFont(new Font("Dialog", Font.PLAIN, 11));
        line2Label.setForeground(TEXT);

        summaryCard.add(summaryHeader);
        summaryCard.add(Box.createVerticalStrut(4));
        summaryCard.add(line1Label);
        summaryCard.add(Box.createVerticalStrut(2));
        summaryCard.add(line2Label);
        root.add(summaryCard);

        Runnable updateSummary = () -> {
            BookRecord selected = (BookRecord) bookCombo.getSelectedItem();
            if (selected == null) return;
            String catText = selected.category().isBlank() ? "-" : selected.category();
            line1Label.setText("Kitap ID: #" + selected.id() + "  |  ISBN: " + selected.isbn() + "  |  Kategori: " + catText);
            line2Label.setText("Yazar: " + selected.author() + "  |  Durum: " + selected.status());
        };
        updateSummary.run();
        bookCombo.addActionListener(e -> updateSummary.run());

        Object[] options = {"🗑 Kitabı Kalıcı Olarak Sil", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Kitap Silme Onayı",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[1]);

        if (choice == 0) {
            BookRecord selected = (BookRecord) bookCombo.getSelectedItem();
            if (selected == null) return;
            try {
                gateway.deleteBook(selected.id());
                refreshAllData();
                showInfo("Kitap ve raftaki kopyaları katalogdan silindi:\n#" + selected.id() + " — " + selected.title());
            } catch (Exception ex) {
                showError("Silme işlemi engellendi:\n" + ex.getMessage());
            }
        }
    }

    private void showAddCopyDialog() {
        int selectedRow = bookTable.getSelectedRow();
        String defaultBookId = selectedRow >= 0 ? bookModel.getValueAt(selectedRow, 0).toString() : "";
        JTextField bookIdField = new JTextField(defaultBookId);
        JTextField shelfField = new JTextField("Genel Raf");
        JPanel form = createForm("Kitap ID:", bookIdField, "Raf konumu:", shelfField);

        if (JOptionPane.showConfirmDialog(this, form, "Kitaba yeni kopya ekle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                int bookId = Integer.parseInt(bookIdField.getText().trim());
                gateway.addCopy(bookId, shelfField.getText());
                refreshAllData();
                showInfo("Yeni kopya eklendi.");
            } catch (NumberFormatException ex) {
                showWarning("Geçerli bir sayısal Kitap ID girin.");
            } catch (Exception ex) {
                showError("Kopya eklenemedi: " + ex.getMessage());
            }
        }
    }

    private void showAddMemberDialog() {
        JTextField username = new JTextField();
        JTextField name = new JTextField();
        JTextField email = new JTextField();
        JTextField phone = new JTextField();
        JPasswordField password = new JPasswordField();
        JComboBox<String> roleBox = new JComboBox<>(new String[]{"Üye (MEMBER)", "Personel (STAFF)"});

        JPanel form = createForm(
                "Kullanıcı adı:", username,
                "Ad soyad:", name,
                "E-posta:", email,
                "Telefon:", phone,
                "Şifre:", password,
                "Yetki (Rol):", roleBox);

        if (JOptionPane.showConfirmDialog(this, form, "Yeni kullanıcı kaydı",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String pass = new String(password.getPassword()).trim();
            if (username.getText().isBlank() || name.getText().isBlank() || email.getText().isBlank() || pass.isEmpty()) {
                showWarning("Kullanıcı adı, ad soyad, e-posta ve şifre alanları zorunludur.");
                return;
            }
            String selectedRole = roleBox.getSelectedIndex() == 1 ? "STAFF" : "MEMBER";
            try {
                gateway.addMember(username.getText().trim(), name.getText().trim(), email.getText().trim(), phone.getText().trim(), pass, selectedRole);
                refreshAllData();
                showInfo("Yeni kullanıcı (" + selectedRole + ") oluşturuldu.");
            } catch (Exception ex) {
                showError("Kullanıcı eklenemedi: " + ex.getMessage());
            }
        }
    }

    private void showEditMemberDialog() {
        List<Object[]> rawMembers;
        try {
            rawMembers = gateway.getAllMembers();
        } catch (Exception ex) {
            showError("Kullanıcı listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (rawMembers.isEmpty()) {
            showWarning("Düzenlenecek kayıtlı kullanıcı bulunmuyor.");
            return;
        }

        List<MemberRecord> records = new ArrayList<>();
        for (Object[] row : rawMembers) {
            int id = Integer.parseInt(row[0].toString());
            String username = row[1] == null ? "" : row[1].toString();
            String name = row[2] == null ? "" : row[2].toString();
            String email = row[3] == null ? "" : row[3].toString();
            String phone = (row[4] == null || "-".equals(row[4].toString())) ? "" : row[4].toString();
            records.add(new MemberRecord(id, username, name, email, phone));
        }

        int preselectedId = -1;
        int selectedRow = memberTable.getSelectedRow();
        if (selectedRow >= 0) {
            try {
                preselectedId = Integer.parseInt(memberModel.getValueAt(selectedRow, 0).toString());
            } catch (NumberFormatException ignored) {
            }
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(480, 340));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(232, 239, 255));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>✎ Kullanıcı Bilgilerini Düzenle</b><br><span style='color:#4D628A'>Ad soyad, kullanıcı adı, iletişim bilgilerini güncelleyin. Şifreyi değiştirmek istemiyorsanız boş bırakın.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(35, 59, 105));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel selectLbl = new JLabel("Düzenlenecek Kullanıcı:");
        selectLbl.setFont(new Font("Dialog", Font.BOLD, 12));
        selectLbl.setForeground(TEXT);
        selectLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(selectLbl);
        root.add(Box.createVerticalStrut(4));

        JComboBox<MemberRecord> memberCombo = new JComboBox<>(records.toArray(new MemberRecord[0]));
        memberCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        memberCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        memberCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (preselectedId != -1) {
            for (MemberRecord rec : records) {
                if (rec.id() == preselectedId) {
                    memberCombo.setSelectedItem(rec);
                    break;
                }
            }
        }
        root.add(memberCombo);
        root.add(Box.createVerticalStrut(14));

        JTextField usernameField = new JTextField();
        JTextField nameField = new JTextField();
        JTextField emailField = new JTextField();
        JTextField phoneField = new JTextField();
        JPasswordField newPasswordField = new JPasswordField();

        JPanel fieldsPanel = createForm(
                "Kullanıcı adı:", usernameField,
                "Ad soyad:", nameField,
                "E-posta:", emailField,
                "Telefon:", phoneField,
                "Yeni şifre (opsiyonel):", newPasswordField);
        fieldsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(fieldsPanel);

        Runnable populateFields = () -> {
            MemberRecord selected = (MemberRecord) memberCombo.getSelectedItem();
            if (selected == null) return;
            usernameField.setText(selected.username());
            nameField.setText(selected.name());
            emailField.setText(selected.email());
            phoneField.setText(selected.phone());
            newPasswordField.setText("");
        };
        populateFields.run();
        memberCombo.addActionListener(e -> populateFields.run());

        Object[] options = {"Değişiklikleri Kaydet", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Kullanıcı Düzenle",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            MemberRecord selected = (MemberRecord) memberCombo.getSelectedItem();
            if (selected == null) return;
            if (usernameField.getText().isBlank() || nameField.getText().isBlank() || emailField.getText().isBlank()) {
                showWarning("Kullanıcı adı, ad soyad ve e-posta alanları boş bırakılamaz.");
                return;
            }
            try {
                gateway.updateMember(
                        selected.id(),
                        usernameField.getText().trim(),
                        nameField.getText().trim(),
                        emailField.getText().trim(),
                        phoneField.getText().trim(),
                        new String(newPasswordField.getPassword()));
                refreshAllData();
                showInfo("Kullanıcı bilgileri güncellendi (#" + selected.id() + " — " + nameField.getText().trim() + ").");
            } catch (Exception ex) {
                showError("Güncelleme başarısız: " + ex.getMessage());
            }
        }
    }

    private void handleChangeMemberRole() {
        int selectedRow = memberTable.getSelectedRow();
        String defaultId = selectedRow >= 0 ? memberModel.getValueAt(selectedRow, 0).toString() : "";
        JTextField idField = new JTextField(defaultId);
        JComboBox<String> roleBox = new JComboBox<>(new String[]{"Üye (MEMBER)", "Personel (STAFF)"});
        if (selectedRow >= 0 && memberModel.getValueAt(selectedRow, 5).toString().contains("STAFF")) {
            roleBox.setSelectedIndex(0);
        } else {
            roleBox.setSelectedIndex(1);
        }

        JPanel form = createForm("Kullanıcı ID:", idField, "Yeni Yetki (Rol):", roleBox);
        if (JOptionPane.showConfirmDialog(this, form, "Kullanıcı yetkisini değiştir",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                int userId = Integer.parseInt(idField.getText().trim());
                String newRole = roleBox.getSelectedIndex() == 1 ? "STAFF" : "MEMBER";
                gateway.changeMemberRole(userId, newRole);
                refreshAllData();
                showInfo("Kullanıcı yetkisi " + newRole + " olarak güncellendi.");
            } catch (NumberFormatException ex) {
                showWarning("Geçerli bir sayısal Kullanıcı ID girin.");
            } catch (Exception ex) {
                showError("Yetki güncellenemedi: " + ex.getMessage());
            }
        }
    }

    private void handleToggleMember() {
        int selectedRow = memberTable.getSelectedRow();
        String defaultId = selectedRow >= 0 ? memberModel.getValueAt(selectedRow, 0).toString() : "";
        String input = JOptionPane.showInputDialog(this, "Durumu değiştirilecek Kullanıcı ID:", defaultId);
        if (input == null || input.isBlank()) return;
        try {
            gateway.toggleMemberActive(Integer.parseInt(input.trim()));
            refreshAllData();
            showInfo("Kullanıcı durumu güncellendi.");
        } catch (NumberFormatException ex) {
            showWarning("Geçerli bir sayısal Kullanıcı ID girin.");
        } catch (Exception ex) {
            showError("Güncelleme başarısız: " + ex.getMessage());
        }
    }

    private void showLendDialog() {
        List<LibraryGateway.SelectOption> members;
        List<LibraryGateway.SelectOption> copies;
        try {
            members = gateway.getActiveMemberOptions();
            copies = gateway.getAvailableCopyOptions();
        } catch (Exception ex) {
            showError("Üye ve kitap listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (members.isEmpty()) {
            showWarning("Ödünç verilebilecek aktif üye bulunamadı.\nÖnce 'Üyeler / Yetkiler' sekmesinden aktif bir üye oluşturun.");
            return;
        }
        if (copies.isEmpty()) {
            showWarning("Şu an kütüphanede ödünç verilebilir (AVAILABLE) kitap kopyası bulunmuyor.");
            return;
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(500, 345));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(232, 239, 255));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>Kitap Ödünç Verme</b><br><span style='color:#4D628A'>Listeden aktif bir üye ve rafta müsait olan bir kopya seçin.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(35, 59, 105));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel memberTitle = new JLabel("1. Ödünç Alacak Üye (Ad, kullanıcı adı veya ID ile filtreleyin):");
        memberTitle.setFont(new Font("Dialog", Font.BOLD, 12));
        memberTitle.setForeground(TEXT);
        memberTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(memberTitle);
        root.add(Box.createVerticalStrut(4));

        JTextField memberFilter = new JTextField();
        memberFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        memberFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
        memberFilter.setToolTipText("Üye ara...");
        root.add(memberFilter);
        root.add(Box.createVerticalStrut(4));

        JComboBox<LibraryGateway.SelectOption> memberCombo = new JComboBox<>(members.toArray(new LibraryGateway.SelectOption[0]));
        memberCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        memberCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        memberCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(memberCombo);
        root.add(Box.createVerticalStrut(14));

        JLabel copyTitle = new JLabel("2. Verilecek Kitap ve Müsait Kopya (Kitap adı, yazar veya raf ile filtreleyin):");
        copyTitle.setFont(new Font("Dialog", Font.BOLD, 12));
        copyTitle.setForeground(TEXT);
        copyTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(copyTitle);
        root.add(Box.createVerticalStrut(4));

        JTextField copyFilter = new JTextField();
        copyFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        copyFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
        copyFilter.setToolTipText("Kitap veya yazar ara...");
        root.add(copyFilter);
        root.add(Box.createVerticalStrut(4));

        JComboBox<LibraryGateway.SelectOption> copyCombo = new JComboBox<>(copies.toArray(new LibraryGateway.SelectOption[0]));
        copyCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        copyCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        copyCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(copyCombo);
        root.add(Box.createVerticalStrut(14));

        JPanel summaryCard = new JPanel();
        summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
        summaryCard.setBackground(new Color(248, 250, 253));
        summaryCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(10, 12, 10, 12)));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel summaryHeader = new JLabel("İşlem Özeti");
        summaryHeader.setFont(new Font("Dialog", Font.BOLD, 11));
        summaryHeader.setForeground(BLUE);
        JLabel memberSummary = new JLabel();
        memberSummary.setFont(new Font("Dialog", Font.PLAIN, 11));
        memberSummary.setForeground(TEXT);
        JLabel copySummary = new JLabel();
        copySummary.setFont(new Font("Dialog", Font.PLAIN, 11));
        copySummary.setForeground(TEXT);

        summaryCard.add(summaryHeader);
        summaryCard.add(Box.createVerticalStrut(4));
        summaryCard.add(memberSummary);
        summaryCard.add(Box.createVerticalStrut(2));
        summaryCard.add(copySummary);
        root.add(summaryCard);

        Runnable updateSummary = () -> {
            LibraryGateway.SelectOption m = (LibraryGateway.SelectOption) memberCombo.getSelectedItem();
            LibraryGateway.SelectOption c = (LibraryGateway.SelectOption) copyCombo.getSelectedItem();
            memberSummary.setText(m != null ? m.detail() : "Eşleşen aktif üye bulunamadı.");
            copySummary.setText(c != null ? c.detail() : "Eşleşen müsait kopya bulunamadı.");
        };
        updateSummary.run();

        memberCombo.addActionListener(e -> updateSummary.run());
        copyCombo.addActionListener(e -> updateSummary.run());

        attachFilter(memberFilter, members, memberCombo, updateSummary);
        attachFilter(copyFilter, copies, copyCombo, updateSummary);

        Object[] options = {"Ödünç İşlemini Onayla", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Kitap Ödünç Ver",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            LibraryGateway.SelectOption selectedMember = (LibraryGateway.SelectOption) memberCombo.getSelectedItem();
            LibraryGateway.SelectOption selectedCopy = (LibraryGateway.SelectOption) copyCombo.getSelectedItem();
            if (selectedMember == null || selectedCopy == null) {
                showWarning("Lütfen listeden geçerli bir üye ve müsait kitap kopyası seçin.");
                return;
            }
            try {
                gateway.lendBook(selectedMember.id(), selectedCopy.id());
                refreshAllData();
                showInfo("Kitap başarıyla ödünç verildi:\n" + selectedMember.label() + "\n" + selectedCopy.label());
            } catch (Exception ex) {
                showError("Ödünç verme başarısız: " + ex.getMessage());
            }
        }
    }

    private void showReturnDialog() {
        List<LibraryGateway.SelectOption> activeLoans;
        try {
            activeLoans = gateway.getActiveLoanOptions();
        } catch (Exception ex) {
            showError("Aktif ödünç listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (activeLoans.isEmpty()) {
            showInfo("Şu an iade bekleyen aktif bir ödünç kaydı bulunmuyor.");
            return;
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(520, 265));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(225, 245, 236));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>Kitap İade Alma</b><br><span style='color:#2A6B52'>İade alınacak ödünç kaydını seçin. Varsa gecikme cezası otomatik hesaplanır.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(24, 78, 57));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel loanTitle = new JLabel("İade Alınacak Kayıt (Kitap adı, üye adı, kopya ID veya ödünç ID ile filtreleyin):");
        loanTitle.setFont(new Font("Dialog", Font.BOLD, 12));
        loanTitle.setForeground(TEXT);
        loanTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(loanTitle);
        root.add(Box.createVerticalStrut(4));

        JTextField loanFilter = new JTextField();
        loanFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        loanFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
        loanFilter.setToolTipText("Ödünç kaydı ara...");
        root.add(loanFilter);
        root.add(Box.createVerticalStrut(4));

        JComboBox<LibraryGateway.SelectOption> loanCombo = new JComboBox<>(activeLoans.toArray(new LibraryGateway.SelectOption[0]));
        loanCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        loanCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        loanCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        int selectedRow = loanTable.getSelectedRow();
        if (selectedRow >= 0) {
            try {
                int selectedLoanId = Integer.parseInt(loanModel.getValueAt(selectedRow, 0).toString());
                for (LibraryGateway.SelectOption opt : activeLoans) {
                    if (opt.id() == selectedLoanId) {
                        loanCombo.setSelectedItem(opt);
                        break;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }

        root.add(loanCombo);
        root.add(Box.createVerticalStrut(14));

        JPanel summaryCard = new JPanel();
        summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
        summaryCard.setBackground(new Color(248, 250, 253));
        summaryCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(10, 12, 10, 12)));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel summaryHeader = new JLabel("İade ve Ceza Özeti");
        summaryHeader.setFont(new Font("Dialog", Font.BOLD, 11));
        summaryHeader.setForeground(GREEN);
        JLabel line1Label = new JLabel();
        line1Label.setFont(new Font("Dialog", Font.PLAIN, 11));
        line1Label.setForeground(TEXT);
        JLabel line2Label = new JLabel();
        line2Label.setFont(new Font("Dialog", Font.BOLD, 11));

        summaryCard.add(summaryHeader);
        summaryCard.add(Box.createVerticalStrut(4));
        summaryCard.add(line1Label);
        summaryCard.add(Box.createVerticalStrut(3));
        summaryCard.add(line2Label);
        root.add(summaryCard);

        Runnable updateSummary = () -> {
            LibraryGateway.SelectOption selected = (LibraryGateway.SelectOption) loanCombo.getSelectedItem();
            if (selected == null) {
                line1Label.setText("Eşleşen aktif ödünç kaydı bulunamadı.");
                line2Label.setText("");
                return;
            }
            String[] parts = selected.detail().split("\n", 2);
            line1Label.setText(parts[0]);
            String statusLine = parts.length > 1 ? parts[1] : "";
            line2Label.setText(statusLine);
            line2Label.setForeground(statusLine.contains("gecikmiş") ? RED : GREEN);
        };
        updateSummary.run();

        loanCombo.addActionListener(e -> updateSummary.run());
        attachFilter(loanFilter, activeLoans, loanCombo, updateSummary);

        Object[] options = {"İade İşlemini Onayla", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Kitap İade Al",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            LibraryGateway.SelectOption selectedLoan = (LibraryGateway.SelectOption) loanCombo.getSelectedItem();
            if (selectedLoan == null) {
                showWarning("Lütfen listeden geçerli bir ödünç kaydı seçin.");
                return;
            }
            try {
                gateway.returnBook(selectedLoan.id());
                refreshAllData();
                showInfo("İade işlemi tamamlandı:\n" + selectedLoan.label());
            } catch (Exception ex) {
                showError("İade işlemi başarısız: " + ex.getMessage());
            }
        }
    }

    private void showCreateReservationDialog() {
        boolean staff = gateway.isStaff();
        List<LibraryGateway.SelectOption> books;
        List<LibraryGateway.SelectOption> members = List.of();
        try {
            books = gateway.getBookOptions();
            if (staff) {
                members = gateway.getActiveMemberOptions();
            }
        } catch (Exception ex) {
            showError("Kitap listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (books.isEmpty()) {
            showWarning("Katalogda rezervasyon yapılabilecek kayıtlı kitap bulunmuyor.");
            return;
        }
        if (staff && members.isEmpty()) {
            showWarning("Rezervasyon oluşturulabilecek aktif üye bulunamadı.");
            return;
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(500, staff ? 345 : 265));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(232, 239, 255));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel(staff
                ? "<html><b>Yeni Rezervasyon Oluştur (Personel)</b><br><span style='color:#4D628A'>Rezervasyon yapılacak üyeyi ve kitabı seçin.</span></html>"
                : "<html><b>Yeni Kitap Rezervasyonu</b><br><span style='color:#4D628A'>" + gateway.getCurrentUserDisplay() + " hesabınız adına rezerve etmek istediğiniz kitabı seçin.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(35, 59, 105));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JComboBox<LibraryGateway.SelectOption> memberCombo = new JComboBox<>(members.toArray(new LibraryGateway.SelectOption[0]));
        if (staff) {
            JLabel memberTitle = new JLabel("1. Rezervasyon Sahibi Üye (Ad, kullanıcı adı veya ID ile filtreleyin):");
            memberTitle.setFont(new Font("Dialog", Font.BOLD, 12));
            memberTitle.setForeground(TEXT);
            memberTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(memberTitle);
            root.add(Box.createVerticalStrut(4));

            JTextField memberFilter = new JTextField();
            memberFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            memberFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(memberFilter);
            root.add(Box.createVerticalStrut(4));

            memberCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            memberCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
            memberCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(memberCombo);
            root.add(Box.createVerticalStrut(14));

            attachFilter(memberFilter, members, memberCombo, () -> {});
        }

        JLabel bookTitle = new JLabel((staff ? "2. " : "") + "Rezerve Edilecek Kitap (Kitap adı, yazar veya ISBN ile filtreleyin):");
        bookTitle.setFont(new Font("Dialog", Font.BOLD, 12));
        bookTitle.setForeground(TEXT);
        bookTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(bookTitle);
        root.add(Box.createVerticalStrut(4));

        JTextField bookFilter = new JTextField();
        bookFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        bookFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(bookFilter);
        root.add(Box.createVerticalStrut(4));

        JComboBox<LibraryGateway.SelectOption> bookCombo = new JComboBox<>(books.toArray(new LibraryGateway.SelectOption[0]));
        bookCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        bookCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        bookCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(bookCombo);
        root.add(Box.createVerticalStrut(14));

        JPanel summaryCard = new JPanel();
        summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
        summaryCard.setBackground(new Color(248, 250, 253));
        summaryCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(10, 12, 10, 12)));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel summaryHeader = new JLabel("Rezervasyon Özeti");
        summaryHeader.setFont(new Font("Dialog", Font.BOLD, 11));
        summaryHeader.setForeground(BLUE);
        JLabel ownerLabel = new JLabel();
        ownerLabel.setFont(new Font("Dialog", Font.PLAIN, 11));
        ownerLabel.setForeground(TEXT);
        JLabel bookLabel = new JLabel();
        bookLabel.setFont(new Font("Dialog", Font.PLAIN, 11));
        bookLabel.setForeground(TEXT);

        summaryCard.add(summaryHeader);
        summaryCard.add(Box.createVerticalStrut(4));
        summaryCard.add(ownerLabel);
        summaryCard.add(Box.createVerticalStrut(2));
        summaryCard.add(bookLabel);
        root.add(summaryCard);

        Runnable updateSummary = () -> {
            LibraryGateway.SelectOption b = (LibraryGateway.SelectOption) bookCombo.getSelectedItem();
            if (staff) {
                LibraryGateway.SelectOption m = (LibraryGateway.SelectOption) memberCombo.getSelectedItem();
                ownerLabel.setText(m != null ? m.detail() : "Eşleşen üye bulunamadı.");
            } else {
                ownerLabel.setText("Rezervasyon Sahibi: " + gateway.getCurrentUserDisplay());
            }
            bookLabel.setText(b != null ? b.detail() : "Eşleşen kitap bulunamadı.");
        };
        updateSummary.run();

        bookCombo.addActionListener(e -> updateSummary.run());
        if (staff) {
            memberCombo.addActionListener(e -> updateSummary.run());
        }
        attachFilter(bookFilter, books, bookCombo, updateSummary);

        Object[] options = {"Rezervasyon Oluştur", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Yeni Rezervasyon",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            LibraryGateway.SelectOption selectedBook = (LibraryGateway.SelectOption) bookCombo.getSelectedItem();
            if (selectedBook == null) {
                showWarning("Lütfen listeden bir kitap seçin.");
                return;
            }
            int targetMemberId;
            if (staff) {
                LibraryGateway.SelectOption selectedMember = (LibraryGateway.SelectOption) memberCombo.getSelectedItem();
                if (selectedMember == null) {
                    showWarning("Lütfen listeden aktif bir üye seçin.");
                    return;
                }
                targetMemberId = selectedMember.id();
            } else {
                targetMemberId = gateway.getCurrentUserId();
            }

            try {
                gateway.createReservation(targetMemberId, selectedBook.id());
                refreshAllData();
                showInfo("Rezervasyon talebi oluşturuldu:\n" + selectedBook.label());
            } catch (Exception ex) {
                showError("Rezervasyon oluşturulamadı: " + ex.getMessage());
            }
        }
    }

    private void handleApproveReservationRow(int row) {
        if (row < 0 || row >= reservationModel.getRowCount()) return;
        int resId = Integer.parseInt(reservationModel.getValueAt(row, 0).toString());
        String memberText = reservationModel.getValueAt(row, 1).toString();
        String bookText = reservationModel.getValueAt(row, 2).toString();

        List<LibraryGateway.SelectOption> availableCopies;
        try {
            availableCopies = gateway.getAvailableCopiesForReservation(resId);
        } catch (Exception ex) {
            showError("Müsait kopyalar sorgulanamadı: " + ex.getMessage());
            return;
        }

        if (availableCopies.isEmpty()) {
            showWarning("Bu kitap için şu an rafta müsait (AVAILABLE) kopya bulunmuyor.\nKitap iade edildiğinde veya yeni kopya eklendiğinde talebi onaylayabilirsiniz.");
            return;
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(470, 235));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(225, 245, 236));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>✓ Rezervasyon Talebini Onayla</b><br><span style='color:#2A6B52'>Üyeye ayrılacak müsait kopyayı onaylayın; üyeye otomatik bildirim gönderilir.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(24, 78, 57));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JPanel infoCard = new JPanel();
        infoCard.setLayout(new BoxLayout(infoCard, BoxLayout.Y_AXIS));
        infoCard.setBackground(new Color(248, 250, 253));
        infoCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(8, 12, 8, 12)));
        infoCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel resInfo = new JLabel("Talep #" + resId + "  |  Üye: " + memberText);
        resInfo.setFont(new Font("Dialog", Font.BOLD, 11));
        resInfo.setForeground(TEXT);
        JLabel bookInfo = new JLabel("Kitap: " + bookText);
        bookInfo.setFont(new Font("Dialog", Font.PLAIN, 11));
        bookInfo.setForeground(MUTED);
        infoCard.add(resInfo);
        infoCard.add(Box.createVerticalStrut(3));
        infoCard.add(bookInfo);
        root.add(infoCard);
        root.add(Box.createVerticalStrut(12));

        JLabel copyLbl = new JLabel("Ayrılacak Müsait Kopya:");
        copyLbl.setFont(new Font("Dialog", Font.BOLD, 12));
        copyLbl.setForeground(TEXT);
        copyLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(copyLbl);
        root.add(Box.createVerticalStrut(5));

        JComboBox<LibraryGateway.SelectOption> copyCombo = new JComboBox<>(availableCopies.toArray(new LibraryGateway.SelectOption[0]));
        copyCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        copyCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        copyCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(copyCombo);

        Object[] options = {"✓ Onayla ve Kopyayı Ayır", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Rezervasyon Onayı",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            LibraryGateway.SelectOption selectedCopy = (LibraryGateway.SelectOption) copyCombo.getSelectedItem();
            if (selectedCopy == null) return;
            try {
                gateway.approveReservation(resId, selectedCopy.id());
                refreshAllData();
                showInfo("Rezervasyon talebi onaylandı ve " + selectedCopy.label() + " ayrıldı.");
            } catch (Exception ex) {
                showError("Onay işlemi başarısız: " + ex.getMessage());
            }
        }
    }

    private void handleRejectReservationRow(int row) {
        if (row < 0 || row >= reservationModel.getRowCount()) return;
        int resId = Integer.parseInt(reservationModel.getValueAt(row, 0).toString());
        String memberText = reservationModel.getValueAt(row, 1).toString();
        String bookText = reservationModel.getValueAt(row, 2).toString();
        String statusText = reservationModel.getValueAt(row, 4).toString();

        String detailNote = statusText.startsWith("Hazır")
                ? "Ayrılmış olan kopya tekrar müsait (AVAILABLE) duruma getirilecektir."
                : "Talep reddedilecek ve üyeye bildirim gönderilecektir.";

        Object[] options = {"✗ Talebi Reddet / İptal Et", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                "Talep #" + resId + " — " + bookText + "\nÜye: " + memberText + "\n\n" + detailNote,
                "Rezervasyon Talebini Reddet",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[1]);

        if (choice == 0) {
            try {
                gateway.cancelReservation(resId);
                refreshAllData();
                showInfo("Rezervasyon talebi reddedildi / iptal edildi.");
            } catch (Exception ex) {
                showError("İşlem başarısız: " + ex.getMessage());
            }
        }
    }

    private void showCancelReservationDialog() {
        List<LibraryGateway.SelectOption> cancellable;
        try {
            cancellable = gateway.getCancellableReservationOptions();
        } catch (Exception ex) {
            showError("Rezervasyon listesi yüklenemedi: " + ex.getMessage());
            return;
        }

        if (cancellable.isEmpty()) {
            showInfo("İptal edilebilecek aktif bir rezervasyonunuz bulunmuyor.");
            return;
        }

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setPreferredSize(new Dimension(500, 255));

        JPanel banner = new JPanel(new BorderLayout());
        banner.setBackground(new Color(253, 237, 239));
        banner.setBorder(new EmptyBorder(10, 12, 10, 12));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel bannerText = new JLabel("<html><b>Rezervasyonumu İptal Et</b><br><span style='color:#7D343C'>Yalnızca size ait aktif rezervasyonlar listelenir. İptal etmek istediğiniz kaydı seçin.</span></html>");
        bannerText.setFont(new Font("Dialog", Font.PLAIN, 12));
        bannerText.setForeground(new Color(148, 36, 48));
        banner.add(bannerText, BorderLayout.CENTER);
        root.add(banner);
        root.add(Box.createVerticalStrut(12));

        JLabel title = new JLabel("İptal Edilecek Rezervasyon:");
        title.setFont(new Font("Dialog", Font.BOLD, 12));
        title.setForeground(TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(title);
        root.add(Box.createVerticalStrut(6));

        JComboBox<LibraryGateway.SelectOption> resCombo = new JComboBox<>(cancellable.toArray(new LibraryGateway.SelectOption[0]));
        resCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        resCombo.setFont(new Font("Dialog", Font.PLAIN, 12));
        resCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        int selectedRow = reservationTable.getSelectedRow();
        if (selectedRow >= 0) {
            try {
                int selectedResId = Integer.parseInt(reservationModel.getValueAt(selectedRow, 0).toString());
                for (LibraryGateway.SelectOption opt : cancellable) {
                    if (opt.id() == selectedResId) {
                        resCombo.setSelectedItem(opt);
                        break;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }
        root.add(resCombo);
        root.add(Box.createVerticalStrut(14));

        JPanel summaryCard = new JPanel();
        summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
        summaryCard.setBackground(new Color(248, 250, 253));
        summaryCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(216, 224, 238)),
                new EmptyBorder(10, 12, 10, 12)));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel summaryHeader = new JLabel("Seçili Rezervasyon Detayı");
        summaryHeader.setFont(new Font("Dialog", Font.BOLD, 11));
        summaryHeader.setForeground(RED);
        JLabel line1Label = new JLabel();
        line1Label.setFont(new Font("Dialog", Font.PLAIN, 11));
        line1Label.setForeground(TEXT);
        JLabel line2Label = new JLabel();
        line2Label.setFont(new Font("Dialog", Font.PLAIN, 11));
        line2Label.setForeground(TEXT);

        summaryCard.add(summaryHeader);
        summaryCard.add(Box.createVerticalStrut(4));
        summaryCard.add(line1Label);
        summaryCard.add(Box.createVerticalStrut(2));
        summaryCard.add(line2Label);
        root.add(summaryCard);

        Runnable updateSummary = () -> {
            LibraryGateway.SelectOption selected = (LibraryGateway.SelectOption) resCombo.getSelectedItem();
            if (selected == null) return;
            String[] parts = selected.detail().split("\n", 2);
            line1Label.setText(parts[0]);
            line2Label.setText(parts.length > 1 ? parts[1] : "");
        };
        updateSummary.run();
        resCombo.addActionListener(e -> updateSummary.run());

        Object[] options = {"Rezervasyonu İptal Et", "Vazgeç"};
        int choice = JOptionPane.showOptionDialog(
                this,
                root,
                "Rezervasyon İptal",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) {
            LibraryGateway.SelectOption selected = (LibraryGateway.SelectOption) resCombo.getSelectedItem();
            if (selected == null) return;
            try {
                gateway.cancelReservation(selected.id());
                refreshAllData();
                showInfo("Rezervasyon iptal edildi:\n" + selected.label());
            } catch (Exception ex) {
                showError("İptal işlemi başarısız: " + ex.getMessage());
            }
        }
    }

    private class ReservationActionRenderer implements TableCellRenderer {
        private final JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
        private final JButton approveBtn = createMiniActionButton("✓", new Color(225, 245, 236), new Color(24, 130, 86), new Color(167, 224, 198));
        private final JButton rejectBtn = createMiniActionButton("✗", new Color(253, 237, 239), RED, new Color(245, 194, 200));
        private final JLabel noneLabel = new JLabel("-");

        ReservationActionRenderer() {
            noneLabel.setForeground(MUTED);
            panel.add(approveBtn);
            panel.add(rejectBtn);
            panel.add(noneLabel);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            panel.setBackground(isSelected ? table.getSelectionBackground() : Color.WHITE);
            String code = value == null ? "NONE" : value.toString();
            boolean showApprove = "APPROVE_REJECT".equals(code);
            boolean showReject = "APPROVE_REJECT".equals(code) || "CANCEL_ONLY".equals(code);
            approveBtn.setVisible(showApprove);
            rejectBtn.setVisible(showReject);
            noneLabel.setVisible(!showApprove && !showReject);
            return panel;
        }
    }

    private class ReservationActionEditor extends AbstractCellEditor implements TableCellEditor {
        private final JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
        private final JButton approveBtn = createMiniActionButton("✓", new Color(225, 245, 236), new Color(24, 130, 86), new Color(167, 224, 198));
        private final JButton rejectBtn = createMiniActionButton("✗", new Color(253, 237, 239), RED, new Color(245, 194, 200));
        private int editingRow = -1;
        private String currentCode = "NONE";

        ReservationActionEditor() {
            approveBtn.addActionListener(e -> {
                int targetRow = editingRow;
                fireEditingStopped();
                handleApproveReservationRow(targetRow);
            });
            rejectBtn.addActionListener(e -> {
                int targetRow = editingRow;
                fireEditingStopped();
                handleRejectReservationRow(targetRow);
            });
            panel.add(approveBtn);
            panel.add(rejectBtn);
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            this.editingRow = row;
            this.currentCode = value == null ? "NONE" : value.toString();
            panel.setBackground(table.getSelectionBackground());
            approveBtn.setVisible("APPROVE_REJECT".equals(currentCode));
            rejectBtn.setVisible("APPROVE_REJECT".equals(currentCode) || "CANCEL_ONLY".equals(currentCode));
            return panel;
        }

        @Override
        public Object getCellEditorValue() {
            return currentCode;
        }
    }

    private static JButton createMiniActionButton(String symbol, Color bg, Color fg, Color borderColor) {
        JButton b = new JButton(symbol);
        b.setFont(new Font("Dialog", Font.BOLD, 13));
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor),
                new EmptyBorder(3, 10, 3, 10)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText("✓".equals(symbol) ? "Talebi Onayla ve Kopya Ayır" : "Talebi Reddet / İptal Et");
        return b;
    }

    private void attachFilter(
            JTextField filterField,
            List<LibraryGateway.SelectOption> allItems,
            JComboBox<LibraryGateway.SelectOption> combo,
            Runnable onUpdate) {
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            private void filter() {
                String q = filterField.getText().trim().toLowerCase(Locale.ROOT);
                DefaultComboBoxModel<LibraryGateway.SelectOption> model = new DefaultComboBoxModel<>();
                for (LibraryGateway.SelectOption item : allItems) {
                    if (q.isEmpty()
                            || item.label().toLowerCase(Locale.ROOT).contains(q)
                            || item.detail().toLowerCase(Locale.ROOT).contains(q)) {
                        model.addElement(item);
                    }
                }
                combo.setModel(model);
                onUpdate.run();
            }

            @Override
            public void insertUpdate(DocumentEvent e) { filter(); }

            @Override
            public void removeUpdate(DocumentEvent e) { filter(); }

            @Override
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
    }

    private JPanel createForm(Object... pairs) {
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        for (int i = 0; i < pairs.length; i += 2) {
            form.add(new JLabel(pairs[i].toString()));
            form.add((Component) pairs[i + 1]);
        }
        return form;
    }

    private void showInfo(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Bilgi", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showWarning(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Uyarı", JOptionPane.WARNING_MESSAGE);
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Hata", JOptionPane.ERROR_MESSAGE);
    }

    private JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setForeground(Color.WHITE);
        b.setBackground(BLUE);
        b.setFont(new Font("Dialog", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(10, 15, 10, 15));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        b.setForeground(TEXT);
        b.setBackground(Color.WHITE);
        b.setFont(new Font("Dialog", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(224, 229, 238)),
                new EmptyBorder(9, 14, 9, 14)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton dangerButton(String text) {
        JButton b = new JButton(text);
        b.setForeground(RED);
        b.setBackground(new Color(253, 237, 239));
        b.setFont(new Font("Dialog", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(245, 206, 211)),
                new EmptyBorder(9, 14, 9, 14)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton flatButton(String text) {
        JButton b = new JButton(text);
        b.setForeground(BLUE);
        b.setBackground(Color.WHITE);
        b.setFont(new Font("Dialog", Font.BOLD, 11));
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(8, 10, 8, 10));
        return b;
    }
}