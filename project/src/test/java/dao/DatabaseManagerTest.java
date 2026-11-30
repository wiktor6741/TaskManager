package dao;

import model.Routine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import support.TestDb;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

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

    /** A database as the previous release left it: original schema, some data, user_version 0. */
    private void createVersionZeroDatabase() throws SQLException, IOException {
        Files.createDirectories(dbFile().getParent());
        try (Connection conn = TestDb.open("jdbc:sqlite:" + dbFile())) {
            TestDb.runScript(conn, "schema.sql");
            TestDb.execute(conn, "INSERT INTO Categories (CategoryName) VALUES ('Uni')");
            TestDb.execute(conn, "INSERT INTO Tasks (CategoryID, TaskName, Priority) VALUES (1, 'Report', 3)");
            TestDb.execute(conn, "INSERT INTO Routines (RoutineName, WeekCount) VALUES ('Week', 1)");
            TestDb.execute(conn, "INSERT INTO RoutineElements (ElementName) VALUES ('Gym')");
            TestDb.execute(conn, "INSERT INTO RoutineTimes VALUES (1, 1, 1, 'MON', '10:00', '11:00')");
        }
    }

    @Test
    void createsAFreshDatabaseAtTheLatestVersion() throws SQLException {
        try (Connection conn = new DatabaseManager().getConnection()) {
            assertTrue(Files.exists(dbFile()));
            assertEquals(1, TestDb.queryInt(conn, "PRAGMA user_version"));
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

    @Test
    void migrationKeepsExistingData() throws SQLException, IOException {
        createVersionZeroDatabase();

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertEquals(1, TestDb.queryInt(conn, "PRAGMA user_version"));
            assertEquals("Uni", new CategoryDAO(conn).getAllCategories().getFirst().getName());
            assertEquals("Report", new TaskDAO(conn).getActiveTasks().getFirst().getName());
            assertEquals("Gym", new RoutineDAO(conn).getAllRoutineElements().get(1).getName());
            assertEquals("10:00", TestDb.queryString(conn, "SELECT start_time FROM routine_times"));
        }
    }

    @Test
    void routinesCanBeLoadedAfterMigration() throws SQLException, IOException {
        createVersionZeroDatabase();

        try (Connection conn = new DatabaseManager().getConnection()) {
            RoutineDAO dao = new RoutineDAO(conn);
            Routine routine = dao.getAllRoutines(dao.getAllRoutineElements()).get(1);

            assertEquals(LocalDate.of(1970, 1, 1), routine.getStartDate());
            assertEquals(1, routine.getAllPairs().size());
        }
    }
}
