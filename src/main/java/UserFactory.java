public class UserFactory {

    static User create(int i, String r) {
        return r.equals("STAFF") ? new Staff(i) : new Member(i);
    }
}