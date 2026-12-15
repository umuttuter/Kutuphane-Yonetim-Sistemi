package ui;

import java.util.List;

public interface LibraryGateway {

    record DashboardStats(int totalBooks, int totalMembers, int activeLoans, int overdueLoans) {}

    record SelectOption(int id, String label, String detail) {
        @Override
        public String toString() {
            return label;
        }
    }

    boolean isStaff();
    int getCurrentUserId();
    String getCurrentUserDisplay();
    void logout() throws Exception;

    DashboardStats getDashboardStats() throws Exception;

    // Kitaplar ve Kopyalar
    List<Object[]> getAllBooks() throws Exception;
    List<Object[]> searchBooks(String query) throws Exception;
    List<SelectOption> getBookOptions() throws Exception;
    void addBook(String isbn, String title, String author, String category) throws Exception;
    void updateBook(int bookId, String isbn, String title, String author, String category) throws Exception;
    void deleteBook(int bookId) throws Exception;
    void addCopy(int bookId, String shelf) throws Exception;

    // Üyeler ve Yetkilendirme
    List<Object[]> getAllMembers() throws Exception;
    void addMember(String username, String name, String email, String phone, String password, String role) throws Exception;
    void updateMember(int userId, String username, String name, String email, String phone, String newPassword) throws Exception;
    void changeMemberRole(int userId, String newRole) throws Exception;
    void toggleMemberActive(int userId) throws Exception;

    // Ödünç ve İade (LoanFacade)
    List<Object[]> getAllLoans() throws Exception;
    List<SelectOption> getActiveMemberOptions() throws Exception;
    List<SelectOption> getAvailableCopyOptions() throws Exception;
    List<SelectOption> getActiveLoanOptions() throws Exception;
    void lendBook(int memberId, int copyId) throws Exception;
    void returnBook(int loanId) throws Exception;

    // Rezervasyonlar (CopyState & Events Observer)
    List<Object[]> getAllReservations() throws Exception;
    List<SelectOption> getCancellableReservationOptions() throws Exception;
    List<SelectOption> getAvailableCopiesForReservation(int reservationId) throws Exception;
    void createReservation(int memberId, int bookId) throws Exception;
    void approveReservation(int reservationId, int copyId) throws Exception;
    void allocateCopyToReservation(int copyId) throws Exception;
    void cancelReservation(int reservationId) throws Exception;

    // Bildirimler
    List<Object[]> getAllNotifications() throws Exception;
}