import java.sql.Connection;
import java.sql.DriverManager;

public class DB {

    static final DB INSTANCE = new DB();

    private DB() {
    }

    Connection open() throws Exception {
        return DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/kutuphane_db",
                System.getenv().getOrDefault("LIB_DB_USER", "root"),
                System.getenv().getOrDefault("LIB_DB_PASSWORD", "")
        );
    }
}