package dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Rebuilds a database left by any earlier version into the version 2 schema, keeping its rows.
 * <p>
 * Earlier builds changed the version 1 layout without raising user_version, and release 0.1.0 could stop half way
 * through upgrading, so this goes by the tables and columns that actually exist instead of trusting the version.
 * The caller runs it in a transaction with foreign keys switched off.
 */
final class SchemaUpgrade {

    /** A way to read a column from an old table, usable when that table has the required column. */
    private record Source(String requiredColumn, String expression) {}

    private record Column(String name, String fallback, List<Source> sources) {}

    private record Table(String name, List<String> oldNames, List<Column> columns) {}

    // the insert triggers replace this with the current time
    private static final String UNSET_TIMESTAMP = "'1970-01-01T00:00:00'";

    private static final List<Table> TABLES = List.of(
            table("categories", List.of("categories"),
                    column("category_id", "NULL", "CategoryID"),
                    column("category_name", "NULL", "CategoryName"),
                    column("description", "NULL")),
            table("routines", List.of("routines"),
                    column("routine_id", "NULL", "RoutineID"),
                    column("routine_name", "NULL", "RoutineName"),
                    column("week_count", "1", "WeekCount"),
                    // some builds stored a date-time here
                    new Column("start_date", "'1970-01-01'",
                            List.of(new Source("start_date", "substr(start_date, 1, 10)")))),
            table("routine_elements", List.of("routine_elements", "RoutineElements"),
                    column("routine_element_id", "NULL", "RoutineElementID"),
                    column("element_name", "NULL", "ElementName"),
                    column("description", "NULL")),
            table("tasks", List.of("tasks"),
                    column("task_id", "NULL", "TaskID"),
                    column("category_id", "NULL", "CategoryID"),
                    column("task_name", "NULL", "TaskName"),
                    column("description", "NULL"),
                    column("expected_duration", "NULL", "ExpectedDuration"),
                    column("goal_end_time", "NULL", "GoalEndTime"),
                    column("deadline", "NULL"),
                    column("priority", "NULL"),
                    column("completed_at", "NULL")),
            table("routine_times", List.of("routine_times", "RoutineTimes"),
                    column("routine_id", "NULL", "RoutineID"),
                    column("routine_element_id", "NULL", "RoutineElementID"),
                    column("week_num", "1", "WeekNum"),
                    column("weekday", "NULL"),
                    timeColumn("start_time", "StartTime", "StartMinute"),
                    timeColumn("end_time", "EndTime", "EndMinute")),
            table("events", List.of("events"),
                    column("event_id", "NULL"),
                    column("event_name", "NULL"),
                    column("task_id", "NULL"),
                    // no build could save events before this column existed, so a missing date fails the upgrade
                    column("date", "NULL"),
                    column("start_time", "NULL"),
                    column("end_time", "NULL")),
            table("event_routine_conflicts", List.of("event_routine_conflicts"),
                    column("event_id", "NULL"),
                    column("routine_id", "NULL"),
                    column("resolution", "NULL")));

    private SchemaUpgrade() {}

    static void run(Connection conn, String versionTwoSchema) throws SQLException {
        dropTriggersAndIndexes(conn);
        Map<String, String> oldTables = setAsideOldTables(conn);

        execute(conn, versionTwoSchema);

        for (Table table : TABLES) {
            for (String oldName : table.oldNames()) {
                String legacy = oldTables.get(oldName.toLowerCase(Locale.ROOT));
                if (legacy != null) {
                    copyRows(conn, legacy, table);
                }
            }
        }

        for (String legacy : oldTables.values()) {
            execute(conn, "DROP TABLE " + legacy);
        }
        // tables from earlier layouts that no version of the app ever stored anything in
        execute(conn, "DROP TABLE IF EXISTS TasksToRoutine");
        execute(conn, "DROP TABLE IF EXISTS task_calendar");
        checkForeignKeys(conn);
    }

    private static Table table(String name, List<String> oldNames, Column... columns) {
        List<Column> all = new ArrayList<>(List.of(columns));
        all.add(column("created_at", UNSET_TIMESTAMP));
        all.add(column("updated_at", UNSET_TIMESTAMP));
        all.add(column("deleted_at", "NULL"));
        return new Table(name, oldNames, all);
    }

    private static Column column(String name, String fallback, String... earlierNames) {
        List<Source> sources = new ArrayList<>();
        sources.add(new Source(name, name));
        for (String earlier : earlierNames) {
            sources.add(new Source(earlier, earlier));
        }
        return new Column(name, fallback, sources);
    }

    /** The first releases stored times as minutes after midnight, where 1440 meant the end of the day. */
    private static Column timeColumn(String name, String textName, String minutesName) {
        String fromMinutes = "printf('%02d:%02d', min(" + minutesName + ", 1439) / 60, min("
                + minutesName + ", 1439) % 60)";
        return new Column(name, "NULL", List.of(
                new Source(name, name),
                new Source(textName, textName),
                new Source(minutesName, fromMinutes)));
    }

    // their names would clash with the ones in the new schema, and triggers must not react to the copying
    private static void dropTriggersAndIndexes(Connection conn) throws SQLException {
        List<String> drops = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT type, name FROM sqlite_master "
                     + "WHERE type IN ('trigger', 'index') AND sql IS NOT NULL")) {
            while (rs.next()) {
                drops.add("DROP " + rs.getString("type") + " \"" + rs.getString("name") + "\"");
            }
        }
        for (String drop : drops) {
            execute(conn, drop);
        }
    }

    /** Renames every old table out of the way and returns lower-case old name -> temporary name. */
    private static Map<String, String> setAsideOldTables(Connection conn) throws SQLException {
        List<String> existing = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rs.next()) {
                existing.add(rs.getString("name"));
            }
        }

        Map<String, String> renamed = new LinkedHashMap<>();
        for (Table table : TABLES) {
            for (String oldName : table.oldNames()) {
                for (String name : existing) {
                    if (name.equalsIgnoreCase(oldName)) {
                        String lower = name.toLowerCase(Locale.ROOT);
                        execute(conn, "ALTER TABLE " + name + " RENAME TO legacy_" + lower);
                        renamed.put(lower, "legacy_" + lower);
                    }
                }
            }
        }
        return renamed;
    }

    private static void copyRows(Connection conn, String from, Table to) throws SQLException {
        Set<String> available = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM pragma_table_info('" + from + "')")) {
            while (rs.next()) {
                available.add(rs.getString("name"));
            }
        }

        List<String> names = new ArrayList<>();
        List<String> values = new ArrayList<>();
        for (Column column : to.columns()) {
            names.add(column.name());
            values.add(column.sources().stream()
                    .filter(source -> available.contains(source.requiredColumn()))
                    .map(Source::expression)
                    .findFirst()
                    .orElse(column.fallback()));
        }
        execute(conn, "INSERT INTO " + to.name() + " (" + String.join(", ", names) + ") SELECT "
                + String.join(", ", values) + " FROM " + from);
    }

    private static void checkForeignKeys(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA foreign_key_check")) {
            if (rs.next()) {
                throw new SQLException("Upgrade would leave a broken reference in table " + rs.getString(1));
            }
        }
    }

    private static void execute(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }
}
