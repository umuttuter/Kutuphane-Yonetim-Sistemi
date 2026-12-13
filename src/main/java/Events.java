import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

public class Events {

    final List<Observer> observers = new ArrayList<>();

    void publish(Connection c, int u, String m)
            throws Exception {

        for (Observer o : observers) {
            o.update(c, u, m);
        }
    }
}