public abstract class User {

    final int id;

    User(int id) {
        this.id = id;
    }

    abstract boolean staff();
}