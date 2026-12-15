import ui.LibraryGateway;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class JdbcLibraryGateway implements LibraryGateway {

    @Override
    public boolean isStaff() {
        return Main.user instanceof Staff;
    }

    @Override
    public int getCurrentUserId() {
        if (Main.user == null) {
            throw new IllegalStateException("Aktif kullanıcı oturumu bulunamadı.");
        }
        return Main.user.id;
    }

    @Override
    public String getCurrentUserDisplay() {
        int id = getCurrentUserId();
        boolean staff = isStaff();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement("SELECT name FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String name = rs.getString("name");
                    if (name != null && !name.isBlank()) {
                        return staff
                                ? "Personel: " + name + " (#" + id + ")"
                                : name + " (#" + id + ")";
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return staff ? "Personel (#" + id + ")" : "Üye (#" + id + ")";
    }

    @Override
    public void logout() throws Exception {
        Main.user = null;
        Main.main(new String[0]);
    }

    private void requireStaff() {
        if (!isStaff()) {
            throw new SecurityException("Bu işlem yalnızca yetkili personel (STAFF) tarafından yapılabilir.");
        }
    }

    @Override
    public DashboardStats getDashboardStats() throws Exception {
        try (Connection conn = DB.INSTANCE.open();
             Statement st = conn.createStatement()) {

            int books = scalarInt(st, "SELECT COUNT(*) FROM books");
            int members = scalarInt(st, "SELECT COUNT(*) FROM users WHERE role = 'MEMBER' AND active = TRUE");
            int loans = scalarInt(st, "SELECT COUNT(*) FROM loans WHERE returned IS NULL");
            int overdue = scalarInt(st, "SELECT COUNT(*) FROM loans WHERE returned IS NULL AND due < CURDATE()");
            return new DashboardStats(books, members, loans, overdue);
        }
    }

    @Override
    public List<Object[]> getAllBooks() throws Exception {
        String sql = """
                SELECT b.id,
                       b.isbn,
                       b.title,
                       b.author,
                       COALESCE(NULLIF(b.category, ''), '-') AS category,
                       COUNT(c.id) AS total_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS available_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'LOANED' THEN 1 ELSE 0 END), 0) AS loaned_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'RESERVED' THEN 1 ELSE 0 END), 0) AS reserved_copies,
                       GROUP_CONCAT(CASE WHEN c.status = 'AVAILABLE' THEN c.id END ORDER BY c.id SEPARATOR ', ') AS avail_ids,
                       (SELECT COUNT(*) FROM reservations r WHERE r.book_id = b.id AND r.status = 'WAITING') AS waiting_count
                FROM books b
                LEFT JOIN copies c ON c.book_id = b.id
                GROUP BY b.id, b.isbn, b.title, b.author, b.category
                ORDER BY b.id DESC
                """;
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return mapBooks(rs);
        }
    }

    @Override
    public List<Object[]> searchBooks(String query) throws Exception {
        String sql = """
                SELECT b.id,
                       b.isbn,
                       b.title,
                       b.author,
                       COALESCE(NULLIF(b.category, ''), '-') AS category,
                       COUNT(c.id) AS total_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS available_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'LOANED' THEN 1 ELSE 0 END), 0) AS loaned_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'RESERVED' THEN 1 ELSE 0 END), 0) AS reserved_copies,
                       GROUP_CONCAT(CASE WHEN c.status = 'AVAILABLE' THEN c.id END ORDER BY c.id SEPARATOR ', ') AS avail_ids,
                       (SELECT COUNT(*) FROM reservations r WHERE r.book_id = b.id AND r.status = 'WAITING') AS waiting_count
                FROM books b
                LEFT JOIN copies c ON c.book_id = b.id
                WHERE b.isbn LIKE ? OR b.title LIKE ? OR b.author LIKE ? OR b.category LIKE ?
                GROUP BY b.id, b.isbn, b.title, b.author, b.category
                ORDER BY b.id DESC
                """;
        String pattern = "%" + query + "%";
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                return mapBooks(rs);
            }
        }
    }

    @Override
    public List<SelectOption> getBookOptions() throws Exception {
        String sql = """
                SELECT b.id,
                       b.isbn,
                       b.title,
                       b.author,
                       COUNT(c.id) AS total_copies,
                       COALESCE(SUM(CASE WHEN c.status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS available_copies,
                       (SELECT COUNT(*) FROM reservations r WHERE r.book_id = b.id AND r.status = 'WAITING') AS waiting_count
                FROM books b
                LEFT JOIN copies c ON c.book_id = b.id
                GROUP BY b.id, b.isbn, b.title, b.author
                ORDER BY b.title ASC, b.id ASC
                """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("id");
                String isbn = rs.getString("isbn");
                String title = rs.getString("title");
                String author = rs.getString("author");
                int total = rs.getInt("total_copies");
                int available = rs.getInt("available_copies");
                int waiting = rs.getInt("waiting_count");

                String queueNote = waiting > 0 ? " | Bekleyen sıra: " + waiting : "";
                String statusNote = available > 0
                        ? "Müsait: " + available + "/" + total + queueNote
                        : "Müsait kopya yok — Onay bekler" + queueNote;
                String label = "#" + id + " — " + title + " (" + author + ") [" + statusNote + "]";
                String detail = "Kitap ID: #" + id + "  |  ISBN: " + isbn + "  |  Müsait: " + available + "/" + total + "  |  Bekleyen Talep: " + waiting;
                options.add(new SelectOption(id, label, detail));
            }
        }
        return options;
    }

    @Override
    public void addBook(String isbn, String title, String author, String category) throws Exception {
        requireStaff();
        if (isbn == null || isbn.isBlank()) {
            throw new IllegalArgumentException("ISBN / Kod alanı zorunludur.");
        }

        String insertBookSql = "INSERT INTO books (isbn, title, author, category) VALUES (?, ?, ?, ?)";
        String insertCopySql = "INSERT INTO copies (book_id, shelf, status) VALUES (?, 'Genel Raf', 'AVAILABLE')";

        try (Connection conn = DB.INSTANCE.open()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psBook = conn.prepareStatement(insertBookSql, Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement psCopy = conn.prepareStatement(insertCopySql)) {

                psBook.setString(1, isbn);
                psBook.setString(2, title);
                psBook.setString(3, author);
                psBook.setString(4, (category == null || category.isBlank()) ? null : category);
                psBook.executeUpdate();

                int bookId = -1;
                try (ResultSet keys = psBook.getGeneratedKeys()) {
                    if (keys.next()) {
                        bookId = keys.getInt(1);
                    }
                }
                if (bookId == -1) {
                    throw new SQLException("Eklenen kitabın ID değeri alınamadı.");
                }

                psCopy.setInt(1, bookId);
                psCopy.executeUpdate();
                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    @Override
    public void updateBook(int bookId, String isbn, String title, String author, String category) throws Exception {
        requireStaff();
        if (isbn == null || isbn.isBlank() || title == null || title.isBlank() || author == null || author.isBlank()) {
            throw new IllegalArgumentException("ISBN / Kod, kitap adı ve yazar alanları zorunludur.");
        }
        String cleanCategory = (category == null || category.isBlank() || "-".equals(category.trim()))
                ? null
                : category.trim();
        try {
            Main.tx(c -> {
                Main.check(Main.num(c, "SELECT COUNT(*) FROM books WHERE id = ?", bookId) > 0,
                        "Güncellenecek kitap bulunamadı.");
                Main.exec(c,
                        "UPDATE books SET isbn = ?, title = ?, author = ?, category = ? WHERE id = ?",
                        isbn.trim(), title.trim(), author.trim(), cleanCategory, bookId);
            });
        } catch (SQLIntegrityConstraintViolationException dup) {
            throw new IllegalArgumentException("Bu ISBN / Kod başka bir kitapta zaten kayıtlı.");
        }
    }

    @Override
    public void deleteBook(int bookId) throws Exception {
        requireStaff();
        try {
            Main.tx(c -> {
                Main.check(Main.num(c, "SELECT COUNT(*) FROM books WHERE id = ?", bookId) > 0,
                        "Silinecek kitap bulunamadı.");
                Main.check(Main.num(c,
                                "SELECT COUNT(*) FROM loans l JOIN copies k ON k.id = l.copy_id WHERE k.book_id = ? AND l.returned IS NULL",
                                bookId) == 0,
                        "Bu kitaba ait şu an ödünçte olan kopya bulunduğu için silinemez. Önce iade işlemini tamamlayın.");
                Main.check(Main.num(c,
                                "SELECT COUNT(*) FROM reservations WHERE book_id = ? AND status IN ('WAITING', 'READY')",
                                bookId) == 0,
                        "Bu kitap için bekleyen veya hazır durumda aktif rezervasyon bulunduğu için silinemez. Önce rezervasyonları iptal edin.");

                Main.exec(c, "DELETE FROM reservations WHERE book_id = ? AND status IN ('DONE', 'CANCELLED')", bookId);
                Main.exec(c, "DELETE FROM copies WHERE book_id = ?", bookId);
                Main.exec(c, "DELETE FROM books WHERE id = ?", bookId);
            });
        } catch (SQLIntegrityConstraintViolationException fk) {
            throw new IllegalStateException("Bu kitaba ait geçmiş ödünç/iade kayıtları bulunduğu için veritabanı bütünlüğü gereği silinemez.");
        }
    }

    @Override
    public void addCopy(int bookId, String shelf) throws Exception {
        requireStaff();
        String targetShelf = (shelf == null || shelf.isBlank()) ? "Genel Raf" : shelf.trim();
        Main.tx(c -> Main.exec(c, "INSERT INTO copies (book_id, shelf, status) VALUES (?, ?, 'AVAILABLE')", bookId, targetShelf));
    }

    @Override
    public List<Object[]> getAllMembers() throws Exception {
        if (!isStaff()) {
            return List.of();
        }
        String sql = "SELECT id, username, name, email, COALESCE(NULLIF(phone, ''), '-') AS phone, role, active " +
                "FROM users ORDER BY id DESC";
        List<Object[]> list = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String role = rs.getString("role");
                boolean active = rs.getBoolean("active");
                list.add(new Object[]{
                        rs.getInt("id"),
                        rs.getString("username"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("phone"),
                        "STAFF".equals(role) ? "Personel (STAFF)" : "Üye (MEMBER)",
                        active ? "Aktif" : "Pasif"
                });
            }
        }
        return list;
    }

    @Override
    public void addMember(String username, String name, String email, String phone, String password, String role) throws Exception {
        requireStaff();
        String normalizedRole = "STAFF".equalsIgnoreCase(role) ? "STAFF" : "MEMBER";
        String hashed = Main.hash(password);
        Main.tx(c -> Main.exec(c,
                "INSERT INTO users (username, name, email, phone, password, role, active) VALUES (?, ?, ?, ?, ?, ?, TRUE)",
                username, name, email, phone.isBlank() ? null : phone, hashed, normalizedRole));
    }

    @Override
    public void updateMember(int userId, String username, String name, String email, String phone, String newPassword) throws Exception {
        requireStaff();
        if (username == null || username.isBlank() || name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Kullanıcı adı, ad soyad ve e-posta alanları zorunludur.");
        }
        String cleanPhone = (phone == null || phone.isBlank() || "-".equals(phone.trim())) ? null : phone.trim();
        String hashedPassword = (newPassword != null && !newPassword.isBlank()) ? Main.hash(newPassword.trim()) : null;

        try {
            Main.tx(c -> {
                Main.check(Main.num(c, "SELECT COUNT(*) FROM users WHERE id = ?", userId) > 0,
                        "Güncellenecek kullanıcı bulunamadı.");
                if (hashedPassword != null) {
                    Main.exec(c,
                            "UPDATE users SET username = ?, name = ?, email = ?, phone = ?, password = ? WHERE id = ?",
                            username.trim(), name.trim(), email.trim(), cleanPhone, hashedPassword, userId);
                } else {
                    Main.exec(c,
                            "UPDATE users SET username = ?, name = ?, email = ?, phone = ? WHERE id = ?",
                            username.trim(), name.trim(), email.trim(), cleanPhone, userId);
                }
            });
        } catch (SQLIntegrityConstraintViolationException dup) {
            throw new IllegalArgumentException("Bu kullanıcı adı veya e-posta adresi başka bir hesapta zaten kullanılıyor.");
        }
    }

    @Override
    public void changeMemberRole(int userId, String newRole) throws Exception {
        requireStaff();
        String normalizedRole = "STAFF".equalsIgnoreCase(newRole) ? "STAFF" : "MEMBER";
        Main.tx(c -> {
            String currentRole = (String) Main.val(c, "SELECT role FROM users WHERE id = ?", userId);
            Main.check(currentRole != null, "Belirtilen ID ile kullanıcı bulunamadı.");
            if ("STAFF".equals(currentRole) && "MEMBER".equals(normalizedRole)) {
                int activeStaffCount = Main.num(c, "SELECT COUNT(*) FROM users WHERE role = 'STAFF' AND active = TRUE");
                Main.check(activeStaffCount > 1, "Sistemde en az bir aktif personel (STAFF) hesabı kalmalıdır.");
            }
            Main.exec(c, "UPDATE users SET role = ? WHERE id = ?", normalizedRole, userId);
        });
    }

    @Override
    public void toggleMemberActive(int userId) throws Exception {
        requireStaff();
        Main.tx(c -> {
            String currentRole = (String) Main.val(c, "SELECT role FROM users WHERE id = ?", userId);
            Main.check(currentRole != null, "Belirtilen ID ile kullanıcı bulunamadı.");
            boolean isCurrentlyActive = Main.num(c, "SELECT COUNT(*) FROM users WHERE id = ? AND active = TRUE", userId) > 0;
            if ("STAFF".equals(currentRole) && isCurrentlyActive) {
                int activeStaffCount = Main.num(c, "SELECT COUNT(*) FROM users WHERE role = 'STAFF' AND active = TRUE");
                Main.check(activeStaffCount > 1, "Sistemdeki son aktif personel hesabı pasif yapılamaz.");
            }
            Main.exec(c, "UPDATE users SET active = NOT active WHERE id = ?", userId);
        });
    }

    @Override
    public List<Object[]> getAllLoans() throws Exception {
        boolean staff = isStaff();
        String sql = staff
                ? """
                  SELECT l.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         l.copy_id,
                         l.borrowed,
                         l.due,
                         l.returned,
                         CASE WHEN l.returned IS NULL
                              THEN GREATEST(DATEDIFF(CURRENT_DATE, l.due), 0) * l.daily_rate
                              ELSE l.fine
                         END AS current_fine
                  FROM loans l
                  JOIN users u ON u.id = l.user_id
                  JOIN copies c ON c.id = l.copy_id
                  JOIN books b ON b.id = c.book_id
                  ORDER BY l.id DESC
                  """
                : """
                  SELECT l.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         l.copy_id,
                         l.borrowed,
                         l.due,
                         l.returned,
                         CASE WHEN l.returned IS NULL
                              THEN GREATEST(DATEDIFF(CURRENT_DATE, l.due), 0) * l.daily_rate
                              ELSE l.fine
                         END AS current_fine
                  FROM loans l
                  JOIN users u ON u.id = l.user_id
                  JOIN copies c ON c.id = l.copy_id
                  JOIN books b ON b.id = c.book_id
                  WHERE l.user_id = ?
                  ORDER BY l.id DESC
                  """;
        List<Object[]> list = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!staff) {
                ps.setInt(1, getCurrentUserId());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date returned = rs.getDate("returned");
                    list.add(new Object[]{
                            rs.getInt("id"),
                            rs.getString("member_name") + " (#" + rs.getInt("user_id") + ")",
                            rs.getString("title"),
                            rs.getInt("copy_id"),
                            rs.getDate("borrowed"),
                            rs.getDate("due"),
                            returned == null ? "Ödünçte" : returned.toString(),
                            rs.getBigDecimal("current_fine") + " ₺"
                    });
                }
            }
        }
        return list;
    }

    @Override
    public List<SelectOption> getActiveMemberOptions() throws Exception {
        String sql = """
                SELECT id, username, name, email
                FROM users
                WHERE role = 'MEMBER' AND active = TRUE
                ORDER BY name ASC, id ASC
                """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("id");
                String username = rs.getString("username");
                String name = rs.getString("name");
                String email = rs.getString("email");
                String label = "#" + id + " - " + name + " (@" + username + ")";
                String detail = "Üye ID: #" + id + "  |  Ad Soyad: " + name + "  |  E-posta: " + email;
                options.add(new SelectOption(id, label, detail));
            }
        }
        return options;
    }

    @Override
    public List<SelectOption> getAvailableCopyOptions() throws Exception {
        String sql = """
                SELECT c.id AS copy_id,
                       COALESCE(NULLIF(c.shelf, ''), 'Genel Raf') AS shelf,
                       b.title,
                       b.author,
                       b.isbn
                FROM copies c
                JOIN books b ON b.id = c.book_id
                WHERE c.status = 'AVAILABLE'
                ORDER BY b.title ASC, c.id ASC
                """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int copyId = rs.getInt("copy_id");
                String shelf = rs.getString("shelf");
                String title = rs.getString("title");
                String author = rs.getString("author");
                String isbn = rs.getString("isbn");
                String label = title + " (" + author + ") — Kopya #" + copyId + " [" + shelf + "]";
                String detail = "Kopya ID: #" + copyId + "  |  ISBN: " + isbn + "  |  Raf: " + shelf;
                options.add(new SelectOption(copyId, label, detail));
            }
        }
        return options;
    }

    @Override
    public List<SelectOption> getActiveLoanOptions() throws Exception {
        String sql = """
                SELECT l.id AS loan_id,
                       u.name AS member_name,
                       u.username,
                       u.id AS user_id,
                       b.title,
                       l.copy_id,
                       l.borrowed,
                       l.due,
                       DATEDIFF(CURRENT_DATE, l.due) AS overdue_days,
                       GREATEST(DATEDIFF(CURRENT_DATE, l.due), 0) * l.daily_rate AS current_fine
                FROM loans l
                JOIN users u ON u.id = l.user_id
                JOIN copies c ON c.id = l.copy_id
                JOIN books b ON b.id = c.book_id
                WHERE l.returned IS NULL
                ORDER BY l.due ASC, l.id DESC
                """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int loanId = rs.getInt("loan_id");
                String memberName = rs.getString("member_name");
                String username = rs.getString("username");
                int userId = rs.getInt("user_id");
                String title = rs.getString("title");
                int copyId = rs.getInt("copy_id");
                Date borrowed = rs.getDate("borrowed");
                Date due = rs.getDate("due");
                int overdueDays = rs.getInt("overdue_days");
                BigDecimal fineBd = rs.getBigDecimal("current_fine");
                String fine = fineBd != null ? fineBd.toPlainString() : "0";

                String label = "#" + loanId + " — " + title + " (Kopya #" + copyId + ") | " + memberName
                        + (overdueDays > 0 ? " [GECİKMİŞ: " + overdueDays + " gün]" : "");
                String line1 = "Üye: " + memberName + " (@" + username + ", #" + userId + ")  |  Alış: " + borrowed + "  |  Son Teslim: " + due;
                String line2 = overdueDays > 0
                        ? "Durum: " + overdueDays + " gün gecikmiş  |  Gecikme Cezası: " + fine + " ₺"
                        : "Durum: Zamanında iade  |  Gecikme Cezası: 0 ₺";
                options.add(new SelectOption(loanId, label, line1 + "\n" + line2));
            }
        }
        return options;
    }

    @Override
    public void lendBook(int memberId, int copyId) throws Exception {
        requireStaff();
        new LoanFacade(Main.user).lend(memberId, copyId);
    }

    @Override
    public void returnBook(int loanId) throws Exception {
        requireStaff();
        new LoanFacade(Main.user).back(loanId);
    }

    @Override
    public List<Object[]> getAllReservations() throws Exception {
        boolean staff = isStaff();
        String sql = staff
                ? """
                  SELECT r.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         b.id AS book_id,
                         r.copy_id,
                         r.status,
                         CASE WHEN r.status = 'WAITING'
                              THEN (SELECT COUNT(*)
                                    FROM reservations r2
                                    WHERE r2.book_id = r.book_id
                                      AND r2.status = 'WAITING'
                                      AND r2.id <= r.id)
                              ELSE 0
                         END AS queue_pos
                  FROM reservations r
                  JOIN users u ON u.id = r.user_id
                  JOIN books b ON b.id = r.book_id
                  ORDER BY CASE r.status WHEN 'WAITING' THEN 0 WHEN 'READY' THEN 1 ELSE 2 END,
                           CASE WHEN r.status = 'WAITING' THEN r.id ELSE -r.id END ASC
                  """
                : """
                  SELECT r.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         b.id AS book_id,
                         r.copy_id,
                         r.status,
                         CASE WHEN r.status = 'WAITING'
                              THEN (SELECT COUNT(*)
                                    FROM reservations r2
                                    WHERE r2.book_id = r.book_id
                                      AND r2.status = 'WAITING'
                                      AND r2.id <= r.id)
                              ELSE 0
                         END AS queue_pos
                  FROM reservations r
                  JOIN users u ON u.id = r.user_id
                  JOIN books b ON b.id = r.book_id
                  WHERE r.user_id = ?
                  ORDER BY r.id DESC
                  """;
        List<Object[]> list = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!staff) {
                ps.setInt(1, getCurrentUserId());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int copyId = rs.getInt("copy_id");
                    String copyText = rs.wasNull() ? "-" : "Kopya #" + copyId;
                    String rawStatus = rs.getString("status");
                    int queuePos = rs.getInt("queue_pos");
                    String statusTr = translateReservationStatus(rawStatus, queuePos);

                    if (staff) {
                        String actionCode = switch (rawStatus) {
                            case "WAITING" -> "APPROVE_REJECT";
                            case "READY" -> "CANCEL_ONLY";
                            default -> "NONE";
                        };
                        list.add(new Object[]{
                                rs.getInt("id"),
                                rs.getString("member_name") + " (#" + rs.getInt("user_id") + ")",
                                rs.getString("title") + " (#" + rs.getInt("book_id") + ")",
                                copyText,
                                statusTr,
                                actionCode
                        });
                    } else {
                        list.add(new Object[]{
                                rs.getInt("id"),
                                rs.getString("member_name") + " (#" + rs.getInt("user_id") + ")",
                                rs.getString("title") + " (#" + rs.getInt("book_id") + ")",
                                copyText,
                                statusTr
                        });
                    }
                }
            }
        }
        return list;
    }

    @Override
    public List<SelectOption> getCancellableReservationOptions() throws Exception {
        boolean staff = isStaff();
        String sql = staff
                ? """
                  SELECT r.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         b.id AS book_id,
                         r.copy_id,
                         r.status,
                         CASE WHEN r.status = 'WAITING'
                              THEN (SELECT COUNT(*)
                                    FROM reservations r2
                                    WHERE r2.book_id = r.book_id
                                      AND r2.status = 'WAITING'
                                      AND r2.id <= r.id)
                              ELSE 0
                         END AS queue_pos
                  FROM reservations r
                  JOIN users u ON u.id = r.user_id
                  JOIN books b ON b.id = r.book_id
                  WHERE r.status IN ('WAITING', 'READY')
                  ORDER BY r.id DESC
                  """
                : """
                  SELECT r.id,
                         u.name AS member_name,
                         u.id AS user_id,
                         b.title,
                         b.id AS book_id,
                         r.copy_id,
                         r.status,
                         CASE WHEN r.status = 'WAITING'
                              THEN (SELECT COUNT(*)
                                    FROM reservations r2
                                    WHERE r2.book_id = r.book_id
                                      AND r2.status = 'WAITING'
                                      AND r2.id <= r.id)
                              ELSE 0
                         END AS queue_pos
                  FROM reservations r
                  JOIN users u ON u.id = r.user_id
                  JOIN books b ON b.id = r.book_id
                  WHERE r.user_id = ? AND r.status IN ('WAITING', 'READY')
                  ORDER BY r.id DESC
                  """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!staff) {
                ps.setInt(1, getCurrentUserId());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int resId = rs.getInt("id");
                    String memberName = rs.getString("member_name");
                    int userId = rs.getInt("user_id");
                    String title = rs.getString("title");
                    int bookId = rs.getInt("book_id");
                    int copyId = rs.getInt("copy_id");
                    String copyText = rs.wasNull() ? "Henüz atanmadı" : "Kopya #" + copyId;
                    String statusTr = translateReservationStatus(rs.getString("status"), rs.getInt("queue_pos"));

                    String label = staff
                            ? "#" + resId + " — " + title + " | " + memberName + " [" + statusTr + "]"
                            : "#" + resId + " — " + title + " [" + statusTr + "]";
                    String detail = "Rezervasyon ID: #" + resId + "  |  Kitap: " + title + " (#" + bookId + ")"
                            + "\nÜye: " + memberName + " (#" + userId + ")  |  Ayrılan Kopya: " + copyText + "  |  Durum: " + statusTr;
                    options.add(new SelectOption(resId, label, detail));
                }
            }
        }
        return options;
    }

    @Override
    public List<SelectOption> getAvailableCopiesForReservation(int reservationId) throws Exception {
        String sql = """
                SELECT c.id AS copy_id,
                       COALESCE(NULLIF(c.shelf, ''), 'Genel Raf') AS shelf,
                       b.title,
                       b.isbn
                FROM reservations r
                JOIN books b ON b.id = r.book_id
                JOIN copies c ON c.book_id = b.id
                WHERE r.id = ? AND c.status = 'AVAILABLE'
                ORDER BY c.id ASC
                """;
        List<SelectOption> options = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int copyId = rs.getInt("copy_id");
                    String shelf = rs.getString("shelf");
                    String title = rs.getString("title");
                    String isbn = rs.getString("isbn");
                    String label = "Kopya #" + copyId + " — Raf: " + shelf + " (" + title + ")";
                    String detail = "Ayrılacak Kopya ID: #" + copyId + "  |  Konum: " + shelf + "  |  ISBN: " + isbn;
                    options.add(new SelectOption(copyId, label, detail));
                }
            }
        }
        return options;
    }

    @Override
    public void createReservation(int memberId, int bookId) throws Exception {
        int targetUserId = isStaff() ? memberId : getCurrentUserId();
        try {
            Main.tx(c -> {
                Main.check(Main.num(c, "SELECT COUNT(*) FROM users WHERE id = ? AND active = TRUE", targetUserId) > 0,
                        "Geçerli ve aktif bir üye hesabı bulunamadı.");
                Main.check(Main.num(c, "SELECT COUNT(*) FROM books WHERE id = ?", bookId) > 0,
                        "Seçilen kitap bulunamadı.");
                Main.check(Main.num(c,
                        "SELECT COUNT(*) FROM reservations WHERE user_id = ? AND book_id = ? AND status IN ('WAITING','READY')",
                        targetUserId, bookId) == 0, "Bu üyenin bu kitap için zaten aktif bir rezervasyonu bulunuyor.");
                Main.exec(c, "INSERT INTO reservations (user_id, book_id, status) VALUES (?, ?, 'WAITING')", targetUserId, bookId);
            });
        } catch (SQLIntegrityConstraintViolationException dup) {
            throw new IllegalStateException("Veritabanı kısıtlaması nedeniyle aynı kitaba ikinci talep eklenemedi. Lütfen 1. adımdaki SQL sorgusunu çalıştırın.");
        }
    }

    @Override
    public void approveReservation(int reservationId, int copyId) throws Exception {
        requireStaff();
        Main.tx(c -> {
            String status = (String) Main.val(c, "SELECT status FROM reservations WHERE id = ?", reservationId);
            Main.check("WAITING".equals(status), "Yalnızca 'Bekliyor' durumundaki talepler onaylanabilir.");

            int resBookId = Main.num(c, "SELECT book_id FROM reservations WHERE id = ?", reservationId);
            int copyBookId = Main.num(c, "SELECT book_id FROM copies WHERE id = ?", copyId);
            Main.check(resBookId == copyBookId, "Seçilen kopya rezervasyon yapılan kitaba ait değil.");

            String copyStatus = (String) Main.val(c, "SELECT status FROM copies WHERE id = ?", copyId);
            Main.check("AVAILABLE".equals(copyStatus), "Seçilen kopya artık müsait durumda değil. Müsait kopya olmadan talep onaylanamaz.");

            int userId = Main.num(c, "SELECT user_id FROM reservations WHERE id = ?", reservationId);
            String bookTitle = (String) Main.val(c, "SELECT title FROM books WHERE id = ?", resBookId);

            Main.exec(c, "UPDATE copies SET status = ? WHERE id = ?", Main.state(copyStatus).reserve(), copyId);
            Main.exec(c, "UPDATE reservations SET copy_id = ?, status = 'READY' WHERE id = ?", copyId, reservationId);
            Main.events.publish(c, userId, "'" + bookTitle + "' rezervasyon talebiniz onaylandı (Kopya #" + copyId + ").");
        });
    }

    @Override
    public void allocateCopyToReservation(int copyId) throws Exception {
        requireStaff();
        Main.tx(c -> {
            int bookId = Main.num(c, "SELECT book_id FROM copies WHERE id = ?", copyId);
            int resId = Main.num(c,
                    "SELECT id FROM reservations WHERE book_id = ? AND status = 'WAITING' ORDER BY id LIMIT 1",
                    bookId);
            String currentStatus = (String) Main.val(c, "SELECT status FROM copies WHERE id = ?", copyId);
            Main.exec(c, "UPDATE copies SET status = ? WHERE id = ?", Main.state(currentStatus).reserve(), copyId);
            Main.exec(c, "UPDATE reservations SET copy_id = ?, status = 'READY' WHERE id = ?", copyId, resId);
            Main.events.publish(c, Main.num(c, "SELECT user_id FROM reservations WHERE id = ?", resId), "Rezervasyon hazır");
        });
    }

    @Override
    public void cancelReservation(int reservationId) throws Exception {
        Main.tx(c -> {
            int ownerId = Main.num(c, "SELECT user_id FROM reservations WHERE id = ?", reservationId);
            if (!isStaff() && ownerId != getCurrentUserId()) {
                throw new SecurityException("Yalnızca kendi rezervasyonlarınızı iptal edebilirsiniz.");
            }
            String status = (String) Main.val(c, "SELECT status FROM reservations WHERE id = ?", reservationId);
            Main.check(Set.of("WAITING", "READY").contains(status), "Yalnızca bekleyen veya hazır rezervasyonlar iptal edilebilir.");
            if ("READY".equals(status)) {
                int copyId = Main.num(c, "SELECT copy_id FROM reservations WHERE id = ?", reservationId);
                String copyStatus = (String) Main.val(c, "SELECT status FROM copies WHERE id = ?", copyId);
                Main.exec(c, "UPDATE copies SET status = ? WHERE id = ?", Main.state(copyStatus).cancel(), copyId);
            }
            Main.exec(c, "UPDATE reservations SET status = 'CANCELLED' WHERE id = ?", reservationId);
            if (isStaff()) {
                String bookTitle = (String) Main.val(c,
                        "SELECT b.title FROM reservations r JOIN books b ON b.id = r.book_id WHERE r.id = ?",
                        reservationId);
                Main.events.publish(c, ownerId, "'" + bookTitle + "' rezervasyon talebiniz yönetici tarafından reddedildi / iptal edildi.");
            }
        });
    }

    @Override
    public List<Object[]> getAllNotifications() throws Exception {
        boolean staff = isStaff();
        String sql = staff
                ? """
                  SELECT n.id, u.name, u.id AS user_id, n.message
                  FROM notifications n
                  JOIN users u ON u.id = n.user_id
                  ORDER BY n.id DESC
                  """
                : """
                  SELECT n.id, u.name, u.id AS user_id, n.message
                  FROM notifications n
                  JOIN users u ON u.id = n.user_id
                  WHERE n.user_id = ?
                  ORDER BY n.id DESC
                  """;
        List<Object[]> list = new ArrayList<>();
        try (Connection conn = DB.INSTANCE.open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (!staff) {
                ps.setInt(1, getCurrentUserId());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Object[]{
                            rs.getInt("id"),
                            rs.getString("name") + " (#" + rs.getInt("user_id") + ")",
                            rs.getString("message")
                    });
                }
            }
        }
        return list;
    }

    private String translateReservationStatus(String status, int queuePos) {
        return switch (status) {
            case "WAITING" -> queuePos > 0 ? "Bekliyor (Sıra: " + queuePos + ")" : "Bekliyor";
            case "READY" -> "Hazır (Kopya Ayrıldı)";
            case "DONE" -> "Tamamlandı";
            default -> "İptal Edildi";
        };
    }

    private List<Object[]> mapBooks(ResultSet rs) throws SQLException {
        List<Object[]> list = new ArrayList<>();
        while (rs.next()) {
            int total = rs.getInt("total_copies");
            int available = rs.getInt("available_copies");
            int loaned = rs.getInt("loaned_copies");
            int reserved = rs.getInt("reserved_copies");
            int waiting = rs.getInt("waiting_count");
            String availIds = rs.getString("avail_ids");

            String statusText;
            if (total == 0) {
                statusText = "Kopya Yok";
            } else if (available > 0) {
                statusText = "Mevcut (" + available + "/" + total + ") [Kopya ID: " + availIds + "]";
            } else if (reserved > 0) {
                statusText = "Rezerve (0/" + total + ")";
            } else if (loaned > 0) {
                statusText = "Ödünçte (0/" + total + ")";
            } else {
                statusText = "Kullanım Dışı";
            }

            if (waiting > 0) {
                statusText += " [Bekleyen: " + waiting + "]";
            }

            list.add(new Object[]{
                    rs.getInt("id"),
                    rs.getString("isbn"),
                    rs.getString("title"),
                    rs.getString("author"),
                    rs.getString("category"),
                    statusText
            });
        }
        return list;
    }

    private int scalarInt(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}