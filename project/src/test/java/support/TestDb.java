package support;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Throwaway SQLite databases built from the app's own schema scripts. */
public final class TestDb {
    private TestDb() {}

    /** A fresh, private in-memory database at the latest schema version. */
    public static Connection create() {
        try {
            Connection conn = open("jdbc:sqlite::memory:");
            runScript(conn, "schema_v2.sql");
            execute(conn, "PRAGMA user_version = 2");
            return conn;
        } catch (SQLException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Connection open(String url) throws SQLException {
        Connection conn = DriverManager.getConnection(url);
        execute(conn, "PRAGMA foreign_keys = ON");
        return conn;
    }

    public static void runScript(Connection conn, String resource) throws SQLException, IOException {
        try (InputStream is = TestDb.class.getClassLoader().getResourceAsStream(resource)) {
            if (is == null) throw new IOException("Resource not found: " + resource);
            execute(conn, new String(is.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    public static void execute(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    /** First column of the first row as a string, or null if there is no row. */
    public static String queryString(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    public static int queryInt(Connection conn, String sql) throws SQLException {
        return Integer.parseInt(queryString(conn, sql));
    }
}
