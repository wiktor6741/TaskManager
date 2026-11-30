package dao;

import model.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import support.TestDb;
import util.RoutineEventConflict;
import util.RoutineTimeSpec;
import util.Weekday;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static util.REConflictResolvement.EVENT;
import static util.REConflictResolvement.ROUTINE;

class DaoTest {
    private static final LocalDate DATE = LocalDate.of(2026, 3, 2);

    private Connection conn;
    private TaskDAO tasks;
    private CategoryDAO categories;
    private RoutineDAO routines;
    private EventDAO events;

    @BeforeEach
    void setUp() {
        conn = TestDb.create();
        tasks = new TaskDAO(conn);
        categories = new CategoryDAO(conn);
        routines = new RoutineDAO(conn);
        events = new EventDAO(conn);
    }

    @AfterEach
    void tearDown() throws SQLException {
        conn.close();
    }

    private Task task(String name) {
        Task task = new Task(name);
        tasks.addTask(task);
        return task;
    }

    private Event event() {
        Event event = new Event("A", DATE, LocalTime.of(10, 0), LocalTime.of(11, 0));
        events.addEvent(event);
        return event;
    }

    private Routine routine() {
        Routine routine = new Routine(2, DATE, "Uni");
        routines.addRoutine(routine);
        return routine;
    }

    private RoutineElement element() {
        RoutineElement element = new RoutineElement("Gym");
        element.setDesc("legs");
        routines.addRoutineElement(element);
        return element;
    }

    private static RoutineTimeSpec slot() {
        return new RoutineTimeSpec(LocalTime.of(10, 0), LocalTime.of(11, 0), Weekday.MON, 1);
    }

    private int active(String table) throws SQLException {
        return TestDb.queryInt(conn, "SELECT COUNT(*) FROM " + table + " WHERE deleted_at IS NULL");
    }

    private int total(String table) throws SQLException {
        return TestDb.queryInt(conn, "SELECT COUNT(*) FROM " + table);
    }

    // --- tasks ---

    @Test
    void taskRoundTripsEveryField() {
        Category category = new Category("Uni");
        categories.addCategory(category);
        Task task = new Task("Report");
        task.setCategoryID(category.getId());
        task.setDescription("lab 3");
        task.setPriority(4);
        task.setExpectedDuration(Duration.ofMinutes(90));
        task.setGoalEndTime(LocalDateTime.of(2030, 1, 1, 18, 0));
        task.setDeadline(LocalDateTime.of(2030, 1, 2, 18, 30));

        tasks.addTask(task);
        Task loaded = tasks.getActiveTasks().getFirst();

        assertEquals(task.getId(), loaded.getId());
        assertEquals("Report", loaded.getName());
        assertEquals(category.getId(), loaded.getCategoryID());
        assertEquals("lab 3", loaded.getDescription());
        assertEquals(4, loaded.getPriority());
        assertEquals(task.getExpectedDuration(), loaded.getExpectedDuration());
        assertEquals(task.getGoalEndTime(), loaded.getGoalEndTime());
        assertEquals(task.getDeadline(), loaded.getDeadline());
    }

    @Test
    void optionalTaskFieldsStayNull() {
        task("Bare");

        Task loaded = tasks.getActiveTasks().getFirst();

        assertNull(loaded.getCategoryID());
        assertNull(loaded.getPriority());
        assertNull(loaded.getDescription());
        assertNull(loaded.getExpectedDuration());
        assertNull(loaded.getGoalEndTime());
        assertNull(loaded.getDeadline());
    }

    @Test
    void completedTasksMoveToTheCompletedList() {
        Task done = task("done");

        tasks.completeTask(done.getId());

        assertTrue(tasks.getActiveTasks().isEmpty());
        assertEquals("done", tasks.getCompletedTasks().getFirst().getName());
    }

    @Test
    void deletingATaskIsASoftDelete() throws SQLException {
        Task task = task("A");

        tasks.deleteTask(task.getId());

        assertTrue(tasks.getActiveTasks().isEmpty());
        assertEquals(1, total("tasks"));
        assertEquals(0, active("tasks"));
    }

    @Test
    void taskForAMissingCategoryIsRejected() {
        Task task = new Task("A");
        task.setCategoryID(999);

        assertThrows(RuntimeException.class, () -> tasks.addTask(task));
    }

    @Test
    void clearingTasksRemovesEveryRow() throws SQLException {
        task("A");

        tasks.clear();

        assertEquals(0, total("tasks"));
    }

    // --- categories ---

    @Test
    void categoryRoundTripsAndUpdates() {
        Category category = new Category("Uni");
        category.setDescription("school");
        categories.addCategory(category);
        category.setName("Work");
        category.setDescription("job");

        categories.updateCategory(category);

        Category loaded = categories.getAllCategories().getFirst();
        assertEquals(category.getId(), loaded.getId());
        assertEquals("Work", loaded.getName());
        assertEquals("job", loaded.getDescription());
    }

    @Test
    void deletingACategoryUnlinksItsTasks() throws SQLException {
        Category category = new Category("Uni");
        categories.addCategory(category);
        Task task = new Task("lab");
        task.setCategoryID(category.getId());
        tasks.addTask(task);

        categories.deleteCategory(category.getId());

        assertTrue(categories.getAllCategories().isEmpty());
        assertEquals(1, total("categories"));
        assertNull(tasks.getActiveTasks().getFirst().getCategoryID());
    }

    // --- events ---

    @Test
    void plainAndTaskEventsKeepTheirTypes() {
        Task task = task("Report");
        event();
        events.addEvent(new TaskEvent(task.getId(), "Report", DATE, LocalTime.of(12, 0), LocalTime.of(13, 0)));

        List<Event> loaded = events.getAllEvents();

        assertEquals(2, loaded.size());
        Event plain = loaded.stream().filter(e -> e.getName().equals("A")).findFirst().orElseThrow();
        assertEquals(Event.class, plain.getClass());
        assertEquals(DATE, plain.getDate());
        assertEquals(LocalTime.of(10, 0), plain.getStartTime());
        assertEquals(LocalTime.of(11, 0), plain.getEndTime());
        TaskEvent booked = loaded.stream().filter(TaskEvent.class::isInstance)
                .map(TaskEvent.class::cast).findFirst().orElseThrow();
        assertEquals(task.getId(), booked.getTaskId());
    }

    @Test
    void updatingATaskEventKeepsItsTaskLink() {
        Task task = task("Report");
        TaskEvent booked = new TaskEvent(task.getId(), "Report", DATE, LocalTime.of(12, 0), LocalTime.of(13, 0));
        events.addEvent(booked);
        booked.setDate(DATE.plusDays(1));

        events.updateEvent(booked);

        TaskEvent loaded = assertInstanceOf(TaskEvent.class, events.getAllEvents().getFirst());
        assertEquals(task.getId(), loaded.getTaskId());
        assertEquals(DATE.plusDays(1), loaded.getDate());
    }

    @Test
    void routineEventsAreNeverPersisted() {
        RoutineEvent projected = new RoutineEvent("A", DATE, LocalTime.of(10, 0), LocalTime.of(11, 0), 1, 1);

        assertThrows(IllegalArgumentException.class, () -> events.addEvent(projected));
        assertThrows(IllegalArgumentException.class, () -> events.updateEvent(projected));
        assertThrows(IllegalArgumentException.class, () -> events.deleteEvent(projected));
    }

    @Test
    void deletedEventsCannotBeDeletedAgain() throws SQLException {
        Event event = event();

        events.deleteEvent(event);

        assertTrue(events.getAllEvents().isEmpty());
        assertEquals(1, total("events"));
        assertThrows(IllegalArgumentException.class, () -> events.deleteEvent(event));
    }

    @Test
    void updatingAMissingEventFails() {
        Event missing = new Event("A", DATE, LocalTime.of(10, 0), LocalTime.of(11, 0));
        missing.setId(999);

        assertThrows(IllegalArgumentException.class, () -> events.updateEvent(missing));
    }

    // --- conflicts ---

    @Test
    void conflictRoundTripsWithIdsTheRightWayRound() {
        routine();
        event();
        Event second = event();
        Routine routine = new Routine(1, DATE, "Other");
        routines.addRoutine(routine);

        events.addConflict(new RoutineEventConflict(routine.getId(), second.getId(), EVENT));

        RoutineEventConflict loaded = events.getAllConflicts().getFirst();
        assertEquals(routine.getId(), loaded.getRoutineId());
        assertEquals(second.getId(), loaded.getEventId());
        assertEquals(EVENT, loaded.getResolvement());
    }

    @Test
    void addingAConflictAgainOverwritesAndRevivesIt() throws SQLException {
        RoutineEventConflict conflict = new RoutineEventConflict(routine().getId(), event().getId(), EVENT);
        events.addConflict(conflict);
        events.deleteConflict(conflict);

        conflict.setResolvement(ROUTINE);
        events.addConflict(conflict);

        assertEquals(1, total("event_routine_conflicts"));
        assertEquals(ROUTINE, events.getAllConflicts().getFirst().getResolvement());
    }

    @Test
    void updatingOrDeletingAMissingConflictFails() {
        RoutineEventConflict missing = new RoutineEventConflict(1, 1, EVENT);

        assertThrows(IllegalArgumentException.class, () -> events.updateResolvement(missing));
        assertThrows(IllegalArgumentException.class, () -> events.deleteConflict(missing));
    }

    @Test
    void conflictNeedsAnExistingEventAndRoutine() {
        assertThrows(RuntimeException.class,
                () -> events.addConflict(new RoutineEventConflict(999, 999, EVENT)));
    }

    // --- routines ---

    @Test
    void routineElementsAndSlotsRoundTrip() {
        Routine routine = routine();
        RoutineElement element = element();
        routines.addElementToRoutine(routine, element, slot());

        Map<Integer, RoutineElement> elements = routines.getAllRoutineElements();
        Routine loaded = routines.getAllRoutines(elements).get(routine.getId());

        assertEquals("legs", elements.get(element.getId()).getDesc());
        assertEquals("Uni", loaded.getName());
        assertEquals(2, loaded.getWeekCount());
        assertEquals(DATE, loaded.getStartDate());
        assertEquals("Gym", loaded.getRoutineTimes().get(slot()).getName());
    }

    @Test
    void routineAndElementUpdatesArePersisted() {
        Routine routine = routine();
        RoutineElement element = element();
        routine.setName("Work");
        element.setName("Swim");

        routines.updateRoutine(routine);
        routines.updateRoutineElement(element);

        Map<Integer, RoutineElement> elements = routines.getAllRoutineElements();
        assertEquals("Swim", elements.get(element.getId()).getName());
        assertEquals("Work", routines.getAllRoutines(elements).get(routine.getId()).getName());
    }

    @Test
    void anOccupiedSlotCannotBeOverwritten() {
        Routine routine = routine();
        RoutineElement element = element();
        routines.addElementToRoutine(routine, element, slot());

        assertThrows(IllegalStateException.class,
                () -> routines.addElementToRoutine(routine, element, slot()));
    }

    // --- cascades and triggers ---

    @Test
    void deletingARoutineCascadesToSlotsAndConflicts() throws SQLException {
        Routine routine = routine();
        routines.addElementToRoutine(routine, element(), slot());
        events.addConflict(new RoutineEventConflict(routine.getId(), event().getId(), EVENT));

        routines.deleteRoutine(routine.getId());

        assertEquals(0, active("routine_times"));
        assertEquals(0, active("event_routine_conflicts"));
        assertEquals(1, active("events"));
        assertEquals(1, active("routine_elements"));
    }

    @Test
    void deletingAnElementCascadesToItsSlots() throws SQLException {
        Routine routine = routine();
        RoutineElement element = element();
        routines.addElementToRoutine(routine, element, slot());

        routines.deleteRoutineElement(element.getId());

        assertEquals(0, active("routine_times"));
        assertEquals(1, active("routines"));
    }

    @Test
    void deletingAnEventCascadesToItsConflicts() throws SQLException {
        Event event = event();
        events.addConflict(new RoutineEventConflict(routine().getId(), event.getId(), EVENT));

        events.deleteEvent(event);

        assertEquals(0, active("event_routine_conflicts"));
    }

    @Test
    void deletingATaskCascadesThroughEventsToConflicts() throws SQLException {
        Task task = task("Report");
        TaskEvent booked = new TaskEvent(task.getId(), "Report", DATE, LocalTime.of(12, 0), LocalTime.of(13, 0));
        events.addEvent(booked);
        events.addConflict(new RoutineEventConflict(routine().getId(), booked.getId(), EVENT));

        tasks.deleteTask(task.getId());

        assertEquals(0, active("events"));
        assertEquals(0, active("event_routine_conflicts"));
    }

    @Test
    void insertsAreTimestamped() throws SQLException {
        task("A");
        routine();
        event();

        for (String table : List.of("tasks", "routines", "events")) {
            assertNotEquals("1970-01-01T00:00:00",
                    TestDb.queryString(conn, "SELECT created_at FROM " + table), table);
        }
    }

    @Test
    void updatesRefreshTheTimestamp() throws SQLException {
        Event event = event();
        TestDb.execute(conn, "DROP TRIGGER trg_events_updated_at");
        TestDb.execute(conn, "UPDATE events SET updated_at = '2000-01-01T00:00:00'");
        TestDb.execute(conn, """
                CREATE TRIGGER trg_events_updated_at AFTER UPDATE ON events
                BEGIN
                    UPDATE events SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE event_id = NEW.event_id;
                END""");

        events.updateEvent(event);

        assertNotEquals("2000-01-01T00:00:00", TestDb.queryString(conn, "SELECT updated_at FROM events"));
    }
}
