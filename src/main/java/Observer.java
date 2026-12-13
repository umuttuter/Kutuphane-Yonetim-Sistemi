import java.sql.Connection;

public interface Observer {

    void update(Connection c, int user, String msg)
            throws Exception;
}