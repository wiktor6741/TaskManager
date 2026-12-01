package dao;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DatabaseManager {

    private final Connection conn;

    private final int schemaVersion = 2;


    private int getSchemaVersion(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA user_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void setSchemaVersion(Connection conn, int version) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA user_version = " + version);
        }
    }

    public DatabaseManager() {
        try {
            Path appDir = Paths.get(System.getProperty("user.home"), ".mytodoapp");
            Files.createDirectories(appDir);

            Path dbFile = appDir.resolve("database.db");
            String url = "jdbc:sqlite:" + dbFile.toAbsolutePath();


            conn = DriverManager.getConnection(url);

            try {
                setForeignKeys(true);
                System.out.println("Connection achieved");
                setupOrMigrate(dbFile);
            } catch (Exception e) {
                conn.close();
                throw e;
            }

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Błąd inicjalizacji bazy danych", e);
        }

    }

    private boolean isFreshDatabase() throws SQLException {
        String sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'";

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private void setupOrMigrate(Path dbFile) throws SQLException, IOException {
        boolean fresh = isFreshDatabase();
        int currentUserVersion = getSchemaVersion(conn);
        if (!fresh && currentUserVersion >= schemaVersion) {
            return;
        }

        String schema = readResource("schema_v2.sql");
        if (fresh) {
            inTransaction(() -> runScript(schema));
        } else {
            // anything older than version 2 is rebuilt, because user_version doesn't say which layout it has
            Path backup = backUp(dbFile, currentUserVersion);
            try {
                inTransaction(() -> SchemaUpgrade.run(conn, schema));
            } catch (SQLException e) {
                throw new SQLException("Failed to upgrade the database. It was left unchanged, and there is a copy at "
                        + backup, e);
            }
            System.out.println("Database upgraded to version " + schemaVersion);
        }
    }

    private interface SchemaChange {
        void run() throws SQLException;
    }

    /** Applies the change and the new schema version together, or neither. */
    private void inTransaction(SchemaChange change) throws SQLException {
        setForeignKeys(false); // can only be switched outside a transaction
        conn.setAutoCommit(false);
        try {
            change.run();
            setSchemaVersion(conn, schemaVersion);
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
            setForeignKeys(true);
        }
    }

    private void setForeignKeys(boolean enabled) throws SQLException {
        try (Statement pragma = conn.createStatement()) {
            pragma.execute("PRAGMA foreign_keys = " + (enabled ? "ON" : "OFF"));
        }
    }

    private Path backUp(Path dbFile, int version) throws IOException {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path backup = dbFile.resolveSibling(dbFile.getFileName() + ".backup-v" + version + "-" + time);
        Files.copy(dbFile, backup);
        System.out.println("Database backed up to " + backup);
        return backup;
    }

    private String readResource(String resourcePath) throws IOException {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) throw new RuntimeException("Resource not found: " + resourcePath);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void runScript(String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    public Connection getConnection() {
        return conn;
    }
}
