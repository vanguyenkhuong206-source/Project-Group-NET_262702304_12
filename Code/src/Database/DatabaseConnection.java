package Database;

import Logging.SystemLogger;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Ket noi SQL Server (MSSQL) qua JDBC.
 * Driver: mssql-jdbc-13.4.0.jre11.jar
 * Config doc tu config.properties.
 */
public class DatabaseConnection {

    private static String DB_URL;
    private static String USER;
    private static String PASS;

    static {
        try {
            Properties p = new Properties();
            p.load(new FileInputStream("Code/src/config.properties"));
            String host = p.getProperty("db.host", "localhost");
            String port = p.getProperty("db.port", "1433");
            String name = p.getProperty("db.name", "ltm_db");
            USER = p.getProperty("db.username", "sa");
            PASS = p.getProperty("db.password", "");
            // trustServerCertificate=true: bo qua SSL cert khi chay local
            DB_URL = "jdbc:sqlserver://" + host + ":" + port
                   + ";databaseName=" + name
                   + ";trustServerCertificate=true;encrypt=true;";
        } catch (IOException e) {
            DB_URL = "jdbc:sqlserver://localhost:1433;databaseName=ltm_db"
                   + ";trustServerCertificate=true;encrypt=true;";
            USER   = "sa";
            PASS   = "";
            SystemLogger.warning("Khong doc duoc config.properties, dung gia tri mac dinh.");
        }
    }

    public static Connection getConnection() {
        try {
            // Driver MSSQL tu dong dang ky qua JAR, khong can Class.forName
            return DriverManager.getConnection(DB_URL, USER, PASS);
        } catch (SQLException e) {
            SystemLogger.error("[DB] Loi ket noi CSDL: " + e.getMessage());
            return null;
        }
    }
}
