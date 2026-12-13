public class Available extends CopyState {

    @Override
    String name() {
        return "AVAILABLE";
    }

    @Override
    String lend() {
        return "LOANED";
    }

    @Override
    String reserve() {
        return "RESERVED";
    }
}