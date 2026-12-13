public class Staff extends User {

    Staff(int id) {
        super(id);
    }

    @Override
    boolean staff() {
        return true;
    }
}