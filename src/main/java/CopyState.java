public abstract class CopyState {

    abstract String name();

    void require(String action) {
        throw new IllegalArgumentException(
                "Bu durumda işlem yapılamaz: " + name()
        );
    }

    String lend() {
        require("lend");
        return null;
    }

    String giveBack() {
        require("return");
        return null;
    }

    String reserve() {
        require("reserve");
        return null;
    }

    String cancel() {
        require("cancel");
        return null;
    }
}