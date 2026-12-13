import java.math.BigDecimal;
public class LoanFacade {
    final User actor;
    final FineStrategy fine = new DailyFine();

    LoanFacade(User u) {
        actor = u;
    }

    void lend(int u, int copy) throws Exception {
        Main.check(actor.staff(), "Yetkisiz");
        Main.tx(c -> {
            Main.check(Main.num(c, "SELECT COUNT(*) FROM users WHERE id=? AND role='MEMBER' AND active=1", u) == 1, "Üye uygun değil");
            Main.check(Main.num(c, "SELECT COUNT(*) FROM loans WHERE user_id=? AND returned IS NULL", u) < Main.num(c, "SELECT max_books FROM settings"), "Ödünç limiti dolu");
            Main.check(Main.num(c, "SELECT COUNT(*) FROM loans WHERE user_id=? AND returned IS NULL AND due<CURRENT_DATE", u) == 0, "Gecikmiş kitap var");
            String s = (String) Main.val(c, "SELECT status FROM copies WHERE id=?", copy);
            if (s.equals("RESERVED"))
                Main.check(Main.num(c, "SELECT COUNT(*) FROM reservations WHERE copy_id=? AND user_id=? AND status='READY'", copy, u) == 1, "Başka üyeye ayrılmış");
            else
                Main.check(Main.num(c, "SELECT COUNT(*) FROM reservations WHERE book_id=(SELECT book_id FROM copies WHERE id=?) AND status='WAITING'", copy) == 0, "Önce rezervasyon sırasını işleyin");
            Main.exec(c, "UPDATE copies SET status=? WHERE id=?", Main.state(s).lend(), copy);
            Main.exec(c, "INSERT INTO loans(user_id,copy_id,borrowed,due,daily_rate) SELECT ?,?,CURRENT_DATE,DATE_ADD(CURRENT_DATE,INTERVAL loan_days DAY),daily_rate FROM settings", u, copy);
            Main.exec(c, "UPDATE reservations SET status='DONE' WHERE copy_id=? AND user_id=? AND status='READY'", copy, u);
            Main.events.publish(c, u, "Kitap ödünç verildi");
        });
    }

    void back(int id) throws Exception {
        Main.check(actor.staff(), "Yetkisiz");
        Main.tx(c -> {
            int copy = Main.num(c, "SELECT copy_id FROM loans WHERE id=? AND returned IS NULL", id);
            int u = Main.num(c, "SELECT user_id FROM loans WHERE id=?", id);
            long days = Main.num(c, "SELECT DATEDIFF(CURRENT_DATE,due) FROM loans WHERE id=?", id);
            BigDecimal rate = (BigDecimal) Main.val(c, "SELECT daily_rate FROM loans WHERE id=?", id);
            Main.exec(c, "UPDATE copies SET status=? WHERE id=?", Main.state((String) Main.val(c, "SELECT status FROM copies WHERE id=?", copy)).giveBack(), copy);
            Main.exec(c, "UPDATE loans SET returned=CURRENT_DATE,fine=? WHERE id=?", fine.calculate(days, rate), id);
            Main.events.publish(c, u, "Kitap iade edildi");
        });
    }
}