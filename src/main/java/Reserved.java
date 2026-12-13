public class Reserved extends CopyState {

    @Override
    String name() {
        return "RESERVED";
    }

    @Override
    String lend() {
        return "LOANED";
    }

    @Override
    String cancel() {
        return "AVAILABLE";
    }
}