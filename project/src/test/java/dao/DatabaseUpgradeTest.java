package dao;

import model.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import support.TestDb;
import util.REConflictResolvement;
import util.RoutineEventConflict;
import util.RoutineTimeSpec;
import util.Weekday;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Upgrades databases built from the scripts earlier versions really shipped (src/test/resources/legacy).
 * Never edit those scripts: users' databases look exactly like what they produce.
 */
class DatabaseUpgradeTest {

    @TempDir
    Path home;

    private String originalHome;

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

    private Connection openRaw(Path file) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file);
    }

    private List<Path> backups() throws IOException {
        try (Stream<Path> files = Files.list(dbFile().getParent())) {
            return files.filter(f -> f.getFileName().toString().startsWith("database.db.backup-")).toList();
        }
    }

    private static boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        return TestDb.queryInt(conn, "SELECT COUNT(*) FROM pragma_table_info('" + table + "') WHERE lower(name) = lower('"
                + column + "')") > 0;
    }

    // --- building old databases ---

    /** Version 0 layouts: the original table and column names, user_version never set. */
    private void createVersionZero(String layout) throws SQLException, IOException {
        Files.createDirectories(dbFile().getParent());
        try (Connection conn = TestDb.open("jdbc:sqlite:" + dbFile())) {
            runLikeOldApp(conn, layout);
            TestDb.execute(conn, "INSERT INTO Categories (CategoryID, CategoryName, Description) VALUES (4, 'Uni', 'school')");
            TestDb.execute(conn, "INSERT INTO Tasks (TaskID, CategoryID, TaskName, Description, ExpectedDuration, "
                    + "GoalEndTime, Deadline, Priority) VALUES (7, 4, 'Report', 'lab', 'PT3H', "
                    + "'2030-01-01T10:00', '2030-01-02T10:00', 5)");
        }
    }

    // v0.0.1 split its script on ';' and ran the statements one by one
    private void runLikeOldApp(Connection conn, String layout) throws SQLException, IOException {
        String script = read("legacy/" + layout + "/schema.sql");
        try (Statement stmt = conn.createStatement()) {
            for (String statement : script.split(";")) {
                if (!statement.isBlank()) {
                    try {
                        stmt.execute(statement);
                    } catch (SQLException e) {
                        // one development schema had a broken RoutineTimes statement, so that table never existed
                        if (!layout.equals("dev-unversioned")) throw e;
                    }
                }
            }
        }
    }

    private String read(String resource) throws IOException {
        try (var in = getClass().getClassLoader().getResourceAsStream(resource)) {
            return new String(Objects.requireNonNull(in, resource).readAllBytes());
        }
    }

    /** Version 1 layouts: whatever that build's migration produced, filled with as much data as it could hold. */
    private void createVersionOne(String layout) throws SQLException, IOException {
        Files.createDirectories(dbFile().getParent());
        try (Connection conn = TestDb.open("jdbc:sqlite:" + dbFile())) {
            TestDb.runScript(conn, "legacy/" + layout + "/schema.sql");
            TestDb.runScript(conn, "legacy/" + layout + "/v0tov1.sql");
            assertEquals(1, TestDb.queryInt(conn, "PRAGMA user_version"));

            TestDb.execute(conn, "INSERT INTO categories (category_id, category_name, description) VALUES (4, 'Uni', 'school')");
            TestDb.execute(conn, "INSERT INTO tasks (task_id, category_id, task_name, description, expected_duration, "
                    + "goal_end_time, deadline, priority) VALUES (7, 4, 'Report', 'lab', 'PT3H', "
                    + "'2030-01-01T10:00', '2030-01-02T10:00', 5)");
            String startDate = hasColumn(conn, "routines", "start_date") ? ", start_date" : "";
            String startValue = startDate.isEmpty() ? "" : ", '2026-03-02'";
            TestDb.execute(conn, "INSERT INTO routines (routine_id, routine_name, week_count" + startDate
                    + ") VALUES (3, 'Week', 2" + startValue + ")");
            TestDb.execute(conn, "INSERT INTO routine_elements (routine_element_id, element_name) VALUES (5, 'Gym')");
            TestDb.execute(conn, "INSERT INTO routine_times (routine_id, routine_element_id, week_num, weekday, "
                    + "start_time, end_time) VALUES (3, 5, 2, 'TUE', '10:00', '11:00')");
            if (hasColumn(conn, "events", "date")) {
                TestDb.execute(conn, "INSERT INTO events (event_id, event_name, task_id, date, start_time, end_time) "
                        + "VALUES (9, 'Booked', 7, '2026-03-02', '12:00', '13:00')");
                TestDb.execute(conn, "INSERT INTO events (event_id, event_name, date, start_time, end_time, deleted_at) "
                        + "VALUES (10, 'Removed', '2026-03-03', '12:00', '13:00', '2026-03-04T10:00:00')");
            }
            if (hasColumn(conn, "events", "date") && hasColumn(conn, "event_routine_conflicts", "resolution")) {
                TestDb.execute(conn, "INSERT INTO event_routine_conflicts (event_id, routine_id, resolution) "
                        + "VALUES (9, 3, 'ROUTINE')");
            }
            TestDb.execute(conn, "UPDATE tasks SET created_at = '2026-01-05T08:00:00'");
        }
    }

    // --- what every upgraded database must satisfy ---

    private void assertTaskDataKept(Connection conn) {
        TaskService tasks = new TaskService(conn);
        Task report = tasks.getTasks().getFirst();
        assertEquals(7, report.getId());
        assertEquals("Report", report.getName());
        assertEquals("lab", report.getDescription());
        assertEquals(5, report.getPriority());
        assertEquals(java.time.Duration.ofHours(3), report.getExpectedDuration());
        assertEquals(LocalDateTime.of(2030, 1, 1, 10, 0), report.getGoalEndTime());
        assertEquals(LocalDateTime.of(2030, 1, 2, 10, 0), report.getDeadline());
        assertEquals("Uni", tasks.getTaskCategory(report).getName());
    }

    /** Exercises every table, including the features that depend on the newest indexes. */
    private void assertFullyUsable(Connection conn) throws Exception {
        TaskService tasks = new TaskService(conn);
        Task temporary = new Task("Temporary");
        tasks.addTask(temporary);
        tasks.deleteTask(temporary);
        tasks.addTask(new Task("Temporary"));

        RoutineService routines = new RoutineService(conn);
        Routine routine = routines.createRoutine("Fresh", 1, LocalDate.of(2026, 3, 2));
        RoutineElement element = routines.createRoutineElement("Swim");
        RoutineTimeSpec slot = new RoutineTimeSpec(LocalTime.of(8, 0), LocalTime.of(9, 0), Weekday.MON, 1);
        routines.assignRoutineElement(routine, element, slot);
        routines.unassignRoutineElement(routine, slot);
        routines.assignRoutineElement(routine, element, slot);

        CalendarService calendar = new CalendarService(routines, conn);
        Event event = new Event("Dentist", LocalDate.of(2026, 5, 4), LocalTime.of(8, 30), LocalTime.of(9, 30));
        calendar.addEvent(event);
        calendar.addConflict(new RoutineEventConflict(routine.getId(), event.getId(), REConflictResolvement.EVENT));
        calendar.deleteEvent(event);

        routines.deleteRoutine(routine);
        routines.createRoutine("Fresh", 1, LocalDate.of(2026, 3, 2));
    }

    /** Columns, keys, indexes and triggers, ignoring formatting. */
    private static SortedSet<String> shape(Connection conn) throws SQLException {
        SortedSet<String> shape = new TreeSet<>();
        List<String> tables = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT type, name FROM sqlite_master WHERE sql IS NOT NULL")) {
            while (rs.next()) {
                shape.add(rs.getString(1) + " " + rs.getString(2));
                if (rs.getString(1).equals("table")) tables.add(rs.getString(2));
            }
        }
        for (String table : tables) {
            addRows(conn, shape, table + " column ",
                    "SELECT name, upper(type), \"notnull\", dflt_value, pk FROM pragma_table_info('" + table + "')");
            addRows(conn, shape, table + " foreign key ",
                    "SELECT \"table\", \"from\", \"to\", on_delete FROM pragma_foreign_key_list('" + table + "')");
        }
        return shape;
    }

    private static void addRows(Connection conn, Set<String> into, String prefix, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                StringBuilder row = new StringBuilder(prefix);
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) row.append(rs.getString(i)).append('|');
                into.add(row.toString());
            }
        }
    }

    private void assertCurrentSchema(Connection conn) throws SQLException {
        assertEquals(2, TestDb.queryInt(conn, "PRAGMA user_version"));
        assertEquals(1, TestDb.queryInt(conn, "PRAGMA foreign_keys"));
        assertNull(TestDb.queryString(conn, "SELECT * FROM pragma_foreign_key_check"));
        try (Connection fresh = TestDb.create()) {
            assertEquals(shape(fresh), shape(conn));
        }
    }

    // --- tests ---

    @ParameterizedTest
    @ValueSource(strings = {"v0.0.1", "dev-unversioned"})
    void upgradesAnUnversionedDatabase(String layout) throws Exception {
        createVersionZero(layout);

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertCurrentSchema(conn);
            assertTaskDataKept(conn);
            assertFullyUsable(conn);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"v1-timestamps", "v1-events", "v1-start-date", "v1-event-date", "v1-conflicts",
            "v1-active-names", "v1-release-0.1.0"})
    void upgradesEveryVersionOneLayout(String layout) throws Exception {
        createVersionOne(layout);
        boolean hadStartDate, hadEvents, hadConflicts;
        try (Connection old = openRaw(dbFile())) {
            hadStartDate = hasColumn(old, "routines", "start_date");
            hadEvents = hasColumn(old, "events", "date");
            hadConflicts = hadEvents && hasColumn(old, "event_routine_conflicts", "resolution");
        }

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertCurrentSchema(conn);
            assertTaskDataKept(conn);
            assertEquals("2026-01-05T08:00:00", TestDb.queryString(conn, "SELECT created_at FROM tasks WHERE task_id = 7"));

            RoutineService routines = new RoutineService(conn);
            Routine week = routines.getRoutineList().getFirst();
            assertEquals(3, week.getId());
            assertEquals(2, week.getWeekCount());
            assertEquals(hadStartDate ? LocalDate.of(2026, 3, 2) : LocalDate.of(1970, 1, 1), week.getStartDate());
            assertEquals("Gym", week.getRoutineTimes().get(
                    new RoutineTimeSpec(LocalTime.of(10, 0), LocalTime.of(11, 0), Weekday.TUE, 2)).getName());

            CalendarService calendar = new CalendarService(routines, conn);
            if (hadEvents) {
                TaskEvent booked = assertInstanceOf(TaskEvent.class, calendar.getEventById(9));
                assertEquals(7, booked.getTaskId());
                assertEquals(LocalDate.of(2026, 3, 2), booked.getDate());
                assertNull(calendar.getEventById(10));
                assertEquals("2026-03-04T10:00:00",
                        TestDb.queryString(conn, "SELECT deleted_at FROM events WHERE event_id = 10"));
            }
            if (hadConflicts) {
                assertEquals(REConflictResolvement.ROUTINE,
                        calendar.getRoutineConflicts(week).getFirst().getResolvement());
            }
            assertFullyUsable(conn);
        }
    }

    @Test
    void turnsTheOldDateTimeStartDateIntoADate() throws Exception {
        createVersionOne("v1-start-date");
        try (Connection old = openRaw(dbFile())) {
            TestDb.execute(old, "UPDATE routines SET start_date = '1970-01-01T00:00:00'");
        }

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertEquals(LocalDate.of(1970, 1, 1),
                    new RoutineService(conn).getRoutineList().getFirst().getStartDate());
        }
    }

    /** v0.1.0 failed part way through upgrading a v0.0.1 database and left the changes it had made. */
    private void breakTheWayRelease010Did() throws Exception {
        try (Connection conn = TestDb.open("jdbc:sqlite:" + dbFile())) {
            assertThrows(SQLException.class, () -> TestDb.runScript(conn, "legacy/v1-release-0.1.0/v0tov1.sql"));
            assertEquals(0, TestDb.queryInt(conn, "PRAGMA user_version"));
            assertTrue(hasColumn(conn, "categories", "category_id"), "expected a half-migrated database");
        }
    }

    @Test
    void repairsADatabaseHalfMigratedByRelease010() throws Exception {
        createVersionZero("v0.0.1");
        breakTheWayRelease010Did();

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertCurrentSchema(conn);
            assertTaskDataKept(conn);
            assertFullyUsable(conn);
        }
    }

    @Test
    void repairsAHalfMigratedDatabaseThatWasThenOpenedWithTheOldAppAgain() throws Exception {
        createVersionZero("v0.0.1");
        breakTheWayRelease010Did();
        try (Connection conn = TestDb.open("jdbc:sqlite:" + dbFile())) {
            runLikeOldApp(conn, "v0.0.1"); // recreates empty copies of the tables that had been renamed
        }

        try (Connection conn = new DatabaseManager().getConnection()) {
            assertCurrentSchema(conn);
            assertTaskDataKept(conn);
        }
    }

    @Test
    void convertsRoutineTimesStoredAsMinutes() throws Exception {
        createVersionZero("v0.0.1");
        try (Connection old = openRaw(dbFile())) {
            TestDb.execute(old, "INSERT INTO Routines (RoutineID, RoutineName) VALUES (1, 'Week')");
            TestDb.execute(old, "INSERT INTO RoutineElements (RoutineElementID, ElementName) VALUES (1, 'Gym')");
            TestDb.execute(old, "INSERT INTO RoutineTimes VALUES (1, 1, 'MON', 545, 1440)");
        }

        try (Connection conn = new DatabaseManager().getConnection()) {
            Routine routine = new RoutineService(conn).getRoutineList().getFirst();
            assertEquals(1, routine.getWeekCount());
            assertTrue(routine.getRoutineTimes().containsKey(
                    new RoutineTimeSpec(LocalTime.of(9, 5), LocalTime.of(23, 59), Weekday.MON, 1)));
        }
    }

    @Test
    void backsUpTheOriginalBeforeUpgradingAndOnlyOnce() throws Exception {
        createVersionOne("v1-events");
        byte[] original = Files.readAllBytes(dbFile());

        new DatabaseManager().getConnection().close();
        new DatabaseManager().getConnection().close();

        assertEquals(1, backups().size());
        assertArrayEquals(original, Files.readAllBytes(backups().getFirst()));
    }

    @Test
    void aNewDatabaseNeedsNoBackup() throws Exception {
        try (Connection conn = new DatabaseManager().getConnection()) {
            assertCurrentSchema(conn);
        }

        assertTrue(backups().isEmpty());
    }

    @Test
    void aFailedUpgradeLeavesTheDatabaseAsItWas() throws Exception {
        createVersionOne("v1-events");
        try (Connection old = openRaw(dbFile())) {
            // this layout had no date column, so a row in it cannot be converted
            TestDb.execute(old, "INSERT INTO events (event_name, start_time, end_time) VALUES ('?', '10:00', '11:00')");
        }
        SortedSet<String> shapeBefore;
        try (Connection old = openRaw(dbFile())) {
            shapeBefore = shape(old);
        }

        assertThrows(RuntimeException.class, DatabaseManager::new);

        try (Connection after = openRaw(dbFile())) {
            assertEquals(1, TestDb.queryInt(after, "PRAGMA user_version"));
            assertEquals(shapeBefore, shape(after));
            assertEquals(1, TestDb.queryInt(after, "SELECT COUNT(*) FROM events"));
            assertEquals("Report", TestDb.queryString(after, "SELECT task_name FROM tasks"));
        }
        assertEquals(1, backups().size());
    }
}
