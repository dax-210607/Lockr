package db;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DBconnection {
    private static String url = "jdbc:mysql://localhost:3306/LOCKR";
    private static String user = "root";
    private static String password = "d210607@M";

    static {
        loadProperties();
    }

    private static void loadProperties() {
        File propFile = new File("db.properties");
        if (propFile.exists()) {
            try (FileInputStream fis = new FileInputStream(propFile)) {
                Properties props = new Properties();
                props.load(fis);
                if (props.getProperty("db.url") != null && !props.getProperty("db.url").isBlank()) {
                    url = props.getProperty("db.url").trim();
                }
                if (props.getProperty("db.user") != null && !props.getProperty("db.user").isBlank()) {
                    user = props.getProperty("db.user").trim();
                }
                if (props.getProperty("db.password") != null) {
                    password = props.getProperty("db.password").trim();
                }
            } catch (IOException e) {
                System.out.println("[DB WARNING] Failed to read db.properties, using defaults.");
            }
        }

        // Environment variables override properties file if set
        if (System.getenv("LOCKR_DB_URL") != null) url = System.getenv("LOCKR_DB_URL");
        if (System.getenv("LOCKR_DB_USER") != null) user = System.getenv("LOCKR_DB_USER");
        if (System.getenv("LOCKR_DB_PASSWORD") != null) password = System.getenv("LOCKR_DB_PASSWORD");
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public static Connection getRootConnection() throws SQLException {
        String baseUrl = url;
        if (baseUrl.contains("/LOCKR")) {
            baseUrl = baseUrl.substring(0, baseUrl.indexOf("/LOCKR"));
        }
        if (!baseUrl.endsWith("/")) {
            baseUrl += "/";
        }
        return DriverManager.getConnection(baseUrl, user, password);
    }

    public static String getUrl() { return url; }
    public static String getUser() { return user; }
}
