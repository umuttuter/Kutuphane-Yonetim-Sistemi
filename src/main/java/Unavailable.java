public class Unavailable extends CopyState {

    String s;

    Unavailable(String s) {
        this.s = s;
    }

    @Override
    String name() {
        return s;
    }
}