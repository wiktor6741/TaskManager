package dao;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import support.TestDb;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {

    @TempDir
    Path home;

    private String originalHome;

    // DatabaseManager always opens <user.home>/.mytodoapp/database.db, so point it at a temp directory
    @BeforeEach
    void redirectHome() {
        originalHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restoreHome() {
        System.setProperty("user.home", originalHome);
    }

    private Path dbFile() {
        return home.resolve(".mytodoapp").resolve("database.db");
    }

    @Test
    void createsAFreshDatabaseAtTheLatestVersion() throws SQLException {
        try (Connection conn = new DatabaseManager().getConnection()) {
            assertTrue(Files.exists(dbFile()));
            assertEquals(2, TestDb.queryInt(conn, "PRAGMA user_version"));
            assertEquals(1, TestDb.queryInt(conn, "PRAGMA foreign_keys"));
            assertEquals(1, TestDb.queryInt(conn,
                    "SELECT COUNT(*) FROM sqlite_master WHERE name = 'event_routine_conflicts'"));
        }
    }

    @Test
    void reopeningKeepsDataAndDoesNotMigrateAgain() throws SQLException {
        try (Connection conn = new DatabaseManager().getConnection()) {
            TestDb.execute(conn, "INSERT INTO categories (category_name) VALUES ('Uni')");
        }

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertEquals("Uni", TestDb.queryString(conn, "SELECT category_name FROM categories"));
        }
    }
}
