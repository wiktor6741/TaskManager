package model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import support.TestDb;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static util.OperationMode.*;

class TaskServiceTest {
    private Connection conn;
    private TaskService service;

    @BeforeEach
    void setUp() {
        conn = TestDb.create();
        service = new TaskService(conn);
    }

    @AfterEach
    void tearDown() throws SQLException {
        conn.close();
    }

    private Task added(String name, Integer priority, Integer deadlineInDays) {
        Task task = new Task(name);
        task.setPriority(priority);
        if (deadlineInDays != null) {
            task.setDeadline(LocalDateTime.of(2030, 1, 1, 12, 0).plusDays(deadlineInDays));
        }
        service.addTask(task);
        return task;
    }

    private Category addedCategory(String name) {
        Category category = new Category(name);
        service.addCategory(category);
        return category;
    }

    private List<String> taskNames() {
        return service.getTasks().stream().map(Task::getName).toList();
    }

    private boolean valid(Task task) {
        return service.validateTask(task, TASK_CREATE).isValid();
    }

    @Test
    void aTaskCopyHasEveryFieldAndIsIndependent() {
        Task original = new Task("A");
        original.setId(7);
        original.setCategoryID(3);
        original.setDescription("notes");
        original.setPriority(2);
        original.setExpectedDuration(Duration.ofHours(1));
        original.setGoalEndTime(LocalDateTime.of(2030, 1, 1, 10, 0));
        original.setDeadline(LocalDateTime.of(2030, 1, 2, 10, 0));

        Task copy = original.copy();

        assertEquals(7, copy.getId());
        assertEquals("A", copy.getName());
        assertEquals(3, copy.getCategoryID());
        assertEquals("notes", copy.getDescription());
        assertEquals(2, copy.getPriority());
        assertEquals(original.getExpectedDuration(), copy.getExpectedDuration());
        assertEquals(original.getGoalEndTime(), copy.getGoalEndTime());
        assertEquals(original.getDeadline(), copy.getDeadline());

        copy.setName("B");
        copy.setPriority(5);
        assertEquals("A", original.getName());
        assertEquals(2, original.getPriority());
    }

    @Test
    void taskNameLengthIsValidated() {
        assertFalse(valid(new Task("")));
        assertTrue(valid(new Task("x".repeat(30))));
        assertFalse(valid(new Task("x".repeat(31))));
    }

    @Test
    void datesCannotBeInThePast() {
        Task pastDeadline = new Task("A");
        pastDeadline.setDeadline(LocalDateTime.now().minusDays(1));
        Task pastGoal = new Task("B");
        pastGoal.setGoalEndTime(LocalDateTime.now().minusDays(1));

        assertFalse(valid(pastDeadline));
        assertFalse(valid(pastGoal));
    }

    @Test
    void deadlineCannotBeBeforeTheGoalTime() {
        Task task = new Task("A");
        task.setGoalEndTime(LocalDateTime.now().plusDays(3));
        task.setDeadline(LocalDateTime.now().plusDays(2));
        assertFalse(valid(task));

        task.setDeadline(LocalDateTime.now().plusDays(4));
        assertTrue(valid(task));
    }

    @Test
    void taskNamesMustBeUniqueAmongActiveTasks() {
        Task existing = added("A", null, null);

        assertFalse(valid(new Task("A")));
        assertTrue(service.validateTask(existing, TASK_EDIT).isValid());
    }

    @Test
    void sortsByPriorityHighestFirstWithMissingLast() {
        added("low", 1, null);
        added("none", null, null);
        added("high", 5, null);

        service.sortByPriority();

        assertEquals(List.of("high", "low", "none"), taskNames());
    }

    @Test
    void sortsByDeadlineEarliestFirstWithMissingLast() {
        added("later", null, 10);
        added("none", null, null);
        added("sooner", null, 1);

        service.sortByDeadline();

        assertEquals(List.of("sooner", "later", "none"), taskNames());
    }

    @Test
    void sortsByPriorityThenDeadline() {
        added("high later", 5, 10);
        added("low", 1, 1);
        added("high sooner", 5, 2);

        service.sortByPriorityAndDeadline();

        assertEquals(List.of("high sooner", "high later", "low"), taskNames());
    }

    @Test
    void sortsByDeadlineThenPriority() {
        added("same day low", 1, 2);
        added("later", 5, 10);
        added("same day high", 4, 2);
        added("same day unrated", null, 2);

        service.sortByDeadlineAndPriority();

        assertEquals(List.of("same day high", "same day low", "same day unrated", "later"), taskNames());
    }

    @Test
    void completedAndDeletedTasksLeaveTheList() {
        Task done = added("done", null, null);
        Task removed = added("removed", null, null);
        added("kept", null, null);

        service.completeTask(done);
        service.deleteTask(removed);

        assertEquals(List.of("kept"), taskNames());
        assertEquals(1, new TaskService(conn).getTasks().size());
    }

    @Test
    void editsArePersisted() {
        Task task = added("A", 1, null);
        task.setName("B");
        task.setPriority(null);

        service.editTask(task);

        Task loaded = new TaskService(conn).getTasks().getFirst();
        assertEquals("B", loaded.getName());
        assertNull(loaded.getPriority());
    }

    @Test
    void filteringByCategoryShowsOnlyItsTasks() {
        Category uni = addedCategory("Uni");
        Task inUni = new Task("lab");
        inUni.setCategoryID(uni.getId());
        service.addTask(inUni);
        added("other", null, null);

        service.toggleCategory(uni.getId());
        assertEquals(List.of("lab"), taskNames());

        added("not shown", null, null);
        assertEquals(List.of("lab"), taskNames());

        service.getAllTasks();
        assertEquals(3, service.getTasks().size());
    }

    @Test
    void unknownCategoryFilterIsRejected() {
        assertThrows(RuntimeException.class, () -> service.toggleCategory(999));
    }

    @Test
    void categoriesCanBeAddedRenamedAndLookedUp() {
        Category uni = addedCategory("Uni");
        Task task = new Task("lab");
        task.setCategoryID(uni.getId());

        uni.setName("School");
        service.editCategory(uni);

        assertEquals("School", service.getTaskCategory(task).getName());
        assertEquals("School", new TaskService(conn).getCategoryList().getFirst().getName());
    }

    @Test
    void categoryNameLengthIsValidated() {
        assertFalse(service.validateCategory(new Category(""), CATEGORY_CREATE).isValid());
        assertTrue(service.validateCategory(new Category("x".repeat(20)), CATEGORY_CREATE).isValid());
        assertFalse(service.validateCategory(new Category("x".repeat(21)), CATEGORY_CREATE).isValid());
    }

    @Test
    void deletingACategoryKeepsItsTasks() {
        Category uni = addedCategory("Uni");
        Task task = new Task("lab");
        task.setCategoryID(uni.getId());
        service.addTask(task);

        service.deleteCategory(uni);

        assertTrue(service.getCategoryList().isEmpty());
        Task loaded = new TaskService(conn).getTasks().getFirst();
        assertNull(loaded.getCategoryID());
    }

    @Test
    void tasksInMemoryForgetADeletedCategory() {
        Category uni = addedCategory("Uni");
        Task task = new Task("lab");
        task.setCategoryID(uni.getId());
        service.addTask(task);

        service.deleteCategory(uni);

        assertNull(service.getTasks().getFirst().getCategoryID());
    }

    @Test
    void categoryFilterHidesCompletedAndDeletedTasks() {
        Category uni = addedCategory("Uni");
        Task done = new Task("done");
        done.setCategoryID(uni.getId());
        service.addTask(done);
        service.completeTask(done);

        service.toggleCategory(uni.getId());

        assertTrue(service.getTasks().isEmpty());
    }

    @Test
    void duplicateCategoryNamesAreRejected() {
        addedCategory("Uni");

        // a separate String instance, as text read from a text field would be
        assertFalse(service.validateCategory(new Category(new String("Uni")), CATEGORY_CREATE).isValid());
    }

    @Test
    void aDeletedTasksNameCanBeReused() {
        service.deleteTask(added("A", null, null));
        assertTrue(valid(new Task("A")));

        assertDoesNotThrow(() -> service.addTask(new Task("A")));
    }
}
