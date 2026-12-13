public class Loaned extends CopyState {

    @Override
    String name() {
        return "LOANED";
    }

    @Override
    String giveBack() {
        return "AVAILABLE";
    }
}