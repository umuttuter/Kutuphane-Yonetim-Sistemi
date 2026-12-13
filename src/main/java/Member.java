public class Member extends User {

    Member(int id) {
        super(id);
    }

    @Override
    boolean staff() {
        return false;
    }
}