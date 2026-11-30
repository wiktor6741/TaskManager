package model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import support.TestDb;
import util.ConflictingTimeSpecsException;
import util.RoutineTimeSpec;
import util.Weekday;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoutineServiceTest {
    private static final LocalDate START = LocalDate.of(2026, 3, 2);

    private Connection conn;
    private RoutineService service;
    private Routine routine;
    private RoutineElement gym;
    private final RoutineTimeSpec monday =
            new RoutineTimeSpec(LocalTime.of(10, 0), LocalTime.of(12, 0), Weekday.MON, 1);

    @BeforeEach
    void setUp() throws IOException {
        conn = TestDb.create();
        service = new RoutineService(conn);
        routine = service.createRoutine("Uni", 2, START);
        gym = service.createRoutineElement("Gym");
    }

    @AfterEach
    void tearDown() throws SQLException {
        conn.close();
    }

    /** What a restarted app would load from the database. */
    private Routine reloaded(Routine original) {
        return new RoutineService(conn).getRoutineList().stream()
                .filter(r -> r.getId() == original.getId())
                .findFirst().orElse(null);
    }

    @Test
    void createdRoutineIsPersisted() {
        Routine loaded = reloaded(routine);

        assertEquals("Uni", loaded.getName());
        assertEquals(2, loaded.getWeekCount());
        assertEquals(START, loaded.getStartDate());
    }

    @Test
    void routineNamesAreValidated() {
        assertThrows(IOException.class, () -> service.createRoutine("Uni", 1, START));
        assertThrows(IOException.class, () -> service.createRoutine("", 1, START));
        assertThrows(IOException.class, () -> service.createRoutine("x".repeat(31), 1, START));
        assertDoesNotThrow(() -> service.createRoutine("x".repeat(30), 1, START));
    }

    @Test
    void elementNamesAreValidated() {
        assertThrows(IOException.class, () -> service.createRoutineElement("Gym"));
        assertThrows(IOException.class, () -> service.createRoutineElement(""));
        assertThrows(IOException.class, () -> service.createRoutineElement("x".repeat(31)));
    }

    @Test
    void renamingAnElementPersistsAndRejectsDuplicates() throws IOException {
        service.createRoutineElement("Lunch");

        service.editRoutineElementName(gym, "Swim");

        assertThrows(IOException.class, () -> service.editRoutineElementName(gym, "Lunch"));
        assertTrue(new RoutineService(conn).getRoutineElementList().stream()
                .anyMatch(e -> e.getName().equals("Swim")));
    }

    @Test
    void weekCountAndStartDateEditsArePersisted() {
        service.editRoutineWeekCount(routine, 4);
        service.editRoutineStartDate(routine, START.plusWeeks(1));

        Routine loaded = reloaded(routine);
        assertEquals(4, loaded.getWeekCount());
        assertEquals(START.plusWeeks(1), loaded.getStartDate());
    }

    @Test
    void assignedElementIsPersisted() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);

        assertEquals("Gym", reloaded(routine).getRoutineTimes().get(monday).getName());
    }

    @Test
    void overlappingAssignmentIsRejected() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);

        assertThrows(ConflictingTimeSpecsException.class, () -> service.assignRoutineElement(routine, gym,
                new RoutineTimeSpec(LocalTime.of(11, 0), LocalTime.of(13, 0), Weekday.MON, 1)));
        assertEquals(1, reloaded(routine).getAllPairs().size());
    }

    @Test
    void dailyAssignmentCoversEveryDayOfEveryWeek() throws ConflictingTimeSpecsException {
        service.assignRoutineElementDaily(routine, gym, LocalTime.of(7, 0), LocalTime.of(8, 0));

        assertEquals(14, reloaded(routine).getAllPairs().size());
    }

    @Test
    void dailyAssignmentIsAllOrNothing() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym,
                new RoutineTimeSpec(LocalTime.of(7, 0), LocalTime.of(8, 0), Weekday.SUN, 2));

        assertThrows(ConflictingTimeSpecsException.class,
                () -> service.assignRoutineElementDaily(routine, gym, LocalTime.of(7, 0), LocalTime.of(8, 0)));
        assertEquals(1, reloaded(routine).getAllPairs().size());
    }

    @Test
    void unassigningRemovesTheSlot() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);

        service.unassignRoutineElement(routine, monday);

        assertTrue(reloaded(routine).getAllPairs().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.unassignRoutineElement(routine, monday));
    }

    @Test
    void aFreedSlotCanBeUsedAgain() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);
        service.unassignRoutineElement(routine, monday);

        service.assignRoutineElement(routine, gym, monday);

        assertEquals(1, reloaded(routine).getAllPairs().size());
    }

    @Test
    void changingOnlyTheEndTimeIsPersisted() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);
        RoutineTimeSpec shorter = new RoutineTimeSpec(monday.startTime(), LocalTime.of(11, 0), Weekday.MON, 1);

        service.changeTimeSpec(routine, routine.getAllPairs().getFirst().timeSpec(), shorter);

        Routine loaded = reloaded(routine);
        assertEquals(1, loaded.getAllPairs().size());
        assertTrue(loaded.getRoutineTimes().containsKey(shorter));
    }

    @Test
    void swappingTheElementOfASlotIsPersisted() throws Exception {
        RoutineElement lunch = service.createRoutineElement("Lunch");
        service.assignRoutineElement(routine, gym, monday);

        service.swapElements(routine, monday, lunch);

        assertEquals("Lunch", reloaded(routine).getRoutineTimes().get(monday).getName());
    }

    @Test
    void deletingAnElementRemovesItFromRoutines() throws ConflictingTimeSpecsException {
        service.setCurrentViewedRoutine(routine);
        service.assignRoutineElement(routine, gym, monday);

        service.deleteRoutineElement(gym);

        assertTrue(service.getCurrentViewedRoutine().getAllPairs().isEmpty());
        assertTrue(new RoutineService(conn).getRoutineElementList().isEmpty());
    }

    @Test
    void routinesCanStillBeSwitchedAfterDeletingAnElement() throws Exception {
        Routine other = service.createRoutine("Holiday", 1, START);
        RoutineElement lunch = service.createRoutineElement("Lunch");
        service.assignRoutineElement(other, gym, monday);
        service.assignRoutineElement(routine, lunch, monday);
        service.setCurrentViewedRoutine(routine);

        service.deleteRoutineElement(gym);

        assertSame(routine, service.getCurrentViewedRoutine());
        assertDoesNotThrow(() -> service.setCurrentViewedRoutine(other));
        assertTrue(other.getAllPairs().isEmpty());
        assertEquals(1, routine.getAllPairs().size());
        assertTrue(reloaded(other).getAllPairs().isEmpty());
    }

    @Test
    void renamingAnElementValidatesTheName() {
        assertThrows(IOException.class, () -> service.editRoutineElementName(gym, ""));
        assertThrows(IOException.class, () -> service.editRoutineElementName(gym, "x".repeat(31)));
        assertEquals("Gym", gym.getName());
        assertDoesNotThrow(() -> service.editRoutineElementName(gym, "x".repeat(30)));
    }

    @Test
    void deletingTheViewedRoutineSelectsAnother() throws IOException {
        Routine other = service.createRoutine("Holiday", 1, START);
        service.setCurrentViewedRoutine(routine);

        service.deleteRoutine(routine);

        assertSame(other, service.getCurrentViewedRoutine());
        assertNull(reloaded(routine));
    }

    @Test
    void deletingTheLastRoutineLeavesNoneSelected() {
        service.setCurrentViewedRoutine(routine);

        service.deleteRoutine(routine);

        assertNull(service.getCurrentViewedRoutine());
        assertNull(service.getWeek());
    }

    @Test
    void unknownRoutinesAreRejected() {
        Routine stranger = new Routine(1, START, "Stranger");

        assertThrows(IllegalArgumentException.class, () -> service.deleteRoutine(stranger));
        assertThrows(IllegalArgumentException.class, () -> service.setCurrentViewedRoutine(stranger));
        assertThrows(IllegalArgumentException.class, () -> service.editRoutineWeekCount(stranger, 2));
    }

    @Test
    void viewedWeekStaysWithinTheCycle() {
        service.setCurrentViewedRoutine(routine);

        service.decrementWeek();
        assertEquals(1, service.getWeekNum());

        service.incrementWeek();
        service.incrementWeek();
        assertEquals(2, service.getWeekNum());
    }

    @Test
    void shrinkingAnEmptyCycleClampsTheViewedWeek() {
        service.setCurrentViewedRoutine(routine);
        service.incrementWeek();

        service.editRoutineWeekCount(routine, 1);

        assertEquals(1, service.getWeekNum());
    }

    @Test
    void renamingARoutineIsPersisted() throws IOException {
        service.editRoutineName(routine, "Work");

        assertEquals("Work", reloaded(routine).getName());
    }

    @Test
    void renamingARoutineValidatesTheName() {
        assertThrows(IOException.class, () -> service.editRoutineName(routine, ""));
    }

    @Test
    void elementsInRemovedWeeksStayRemoved() throws ConflictingTimeSpecsException {
        service.assignRoutineElement(routine, gym, monday);
        service.assignRoutineElement(routine, gym,
                new RoutineTimeSpec(monday.startTime(), monday.endTime(), Weekday.MON, 2));

        service.editRoutineWeekCount(routine, 1);
        service.editRoutineWeekCount(routine, 2);

        assertEquals(Set.of(monday), routine.getRoutineTimes().keySet());
        assertEquals(Set.of(monday), reloaded(routine).getRoutineTimes().keySet());
    }

    @Test
    void aDeletedRoutinesNameCanBeReused() {
        service.deleteRoutine(routine);

        assertDoesNotThrow(() -> service.createRoutine("Uni", 1, START));
    }

    @Test
    void anElementCanBeDeletedWhenThereAreNoRoutines() {
        service.deleteRoutine(routine);

        assertDoesNotThrow(() -> service.deleteRoutineElement(gym));
    }
}
