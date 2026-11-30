package model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import support.TestDb;
import util.*;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static util.REConflictResolvement.EVENT;
import static util.REConflictResolvement.ROUTINE;

class CalendarServiceTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

    private Connection conn;
    private RoutineService routines;
    private CalendarService calendar;

    @BeforeEach
    void setUp() {
        conn = TestDb.create();
        routines = new RoutineService(conn);
        calendar = new CalendarService(routines, conn);
    }

    @AfterEach
    void tearDown() throws SQLException {
        conn.close();
    }

    private static Event event(String name, LocalDate date, String start, String end) {
        return new Event(name, date, LocalTime.parse(start), LocalTime.parse(end));
    }

    private Event added(String name, LocalDate date, String start, String end) throws Exception {
        Event event = event(name, date, start, end);
        calendar.addEvent(event);
        return event;
    }

    private static List<String> names(List<Event> events) {
        return events.stream().map(Event::getName).sorted().toList();
    }

    @Test
    void sameWeekRunsFromMondayToSunday() {
        assertTrue(CalendarService.isSameWeek(MONDAY, MONDAY.plusDays(6)));
        assertFalse(CalendarService.isSameWeek(MONDAY, MONDAY.minusDays(1)));
        assertFalse(CalendarService.isSameWeek(MONDAY, MONDAY.plusDays(7)));
    }

    @Nested
    class Events {
        @Test
        void addedEventIsStoredWithAnId() throws Exception {
            Event dentist = added("Dentist", MONDAY, "10:00", "11:00");

            assertTrue(dentist.getId() > 0);
            assertSame(dentist, calendar.getEventById(dentist.getId()));
            assertEquals("Dentist", new CalendarService(routines, conn).getEventById(dentist.getId()).getName());
        }

        @Test
        void unknownIdGivesNull() {
            assertNull(calendar.getEventById(12345));
        }

        @Test
        void allFieldsAreRequired() {
            assertThrows(IOException.class, () -> calendar.addEvent(
                    new Event(null, MONDAY, LocalTime.NOON, LocalTime.of(13, 0))));
            assertThrows(IOException.class, () -> calendar.addEvent(
                    new Event("A", null, LocalTime.NOON, LocalTime.of(13, 0))));
            assertThrows(IOException.class, () -> calendar.addEvent(
                    new Event("A", MONDAY, null, LocalTime.of(13, 0))));
            assertThrows(IOException.class, () -> calendar.addEvent(
                    new Event("A", MONDAY, LocalTime.NOON, null)));
        }

        @Test
        void nameAndTimesAreValidated() {
            assertThrows(IOException.class, () -> calendar.addEvent(event("x".repeat(41), MONDAY, "10:00", "11:00")));
            assertThrows(IOException.class, () -> calendar.addEvent(event("A", MONDAY, "11:00", "11:00")));
            assertThrows(IOException.class, () -> calendar.addEvent(event("A", MONDAY, "12:00", "11:00")));
            assertDoesNotThrow(() -> calendar.addEvent(event("x".repeat(40), MONDAY, "10:00", "11:00")));
        }

        @Test
        void eventsCannotOverlapButMayTouch() throws Exception {
            added("A", MONDAY, "10:00", "11:00");

            assertThrows(ConflictingTimeSpecsException.class,
                    () -> calendar.addEvent(event("B", MONDAY, "10:30", "11:30")));
            assertDoesNotThrow(() -> calendar.addEvent(event("C", MONDAY, "11:00", "12:00")));
            assertDoesNotThrow(() -> calendar.addEvent(event("D", MONDAY.plusDays(1), "10:00", "11:00")));
        }

        @Test
        void updateIsAppliedAndPersisted() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");

            calendar.updateEvent(a, "B", LocalTime.of(10, 30), LocalTime.of(11, 30), MONDAY.plusDays(2));

            Event loaded = new CalendarService(routines, conn).getEventById(a.getId());
            assertEquals("B", loaded.getName());
            assertEquals(MONDAY.plusDays(2), loaded.getDate());
            assertEquals(LocalTime.of(10, 30), loaded.getStartTime());
            assertEquals(LocalTime.of(11, 30), loaded.getEndTime());
        }

        @Test
        void rejectedUpdateLeavesTheEventUnchanged() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");
            added("B", MONDAY, "12:00", "13:00");

            assertThrows(ConflictingTimeSpecsException.class, () -> calendar.updateEvent(
                    a, "A", LocalTime.of(12, 30), LocalTime.of(13, 30), MONDAY));
            assertThrows(IOException.class, () -> calendar.updateEvent(
                    a, "A", LocalTime.of(11, 0), LocalTime.of(10, 0), MONDAY));
            assertThrows(IOException.class, () -> calendar.updateEvent(
                    a, "x".repeat(41), LocalTime.of(10, 0), LocalTime.of(11, 0), MONDAY));

            assertEquals("A", a.getName());
            assertEquals(LocalTime.of(10, 0), a.getStartTime());
        }

        @Test
        void changeEventTimeSpecMovesTheEvent() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");
            added("B", MONDAY, "12:00", "13:00");

            calendar.changeEventTimeSpec(a, LocalTime.of(14, 0), LocalTime.of(15, 0), MONDAY);

            assertEquals(LocalTime.of(14, 0), a.getStartTime());
            assertThrows(ConflictingTimeSpecsException.class, () -> calendar.changeEventTimeSpec(
                    a, LocalTime.of(12, 30), LocalTime.of(13, 30), MONDAY));
        }

        @Test
        void changeEventTimeSpecRejectsReversedTimes() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");

            assertThrows(Exception.class, () -> calendar.changeEventTimeSpec(
                    a, LocalTime.of(15, 0), LocalTime.of(14, 0), MONDAY));
        }

        @Test
        void deletedEventIsGoneAndItsSlotIsFree() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");

            calendar.deleteEvent(a);

            assertNull(calendar.getEventById(a.getId()));
            assertNull(new CalendarService(routines, conn).getEventById(a.getId()));
            assertDoesNotThrow(() -> calendar.addEvent(event("B", MONDAY, "10:00", "11:00")));
        }

        @Test
        void unknownEventsAreRejected() {
            Event stranger = event("A", MONDAY, "10:00", "11:00");

            assertThrows(IllegalArgumentException.class, () -> calendar.deleteEvent(stranger));
            assertThrows(IllegalArgumentException.class, () -> calendar.updateEvent(
                    stranger, "A", LocalTime.of(10, 0), LocalTime.of(11, 0), MONDAY));
        }

        @Test
        void withoutARoutineOnlyTheRequestedWeeksEventsAreReturned() throws Exception {
            added("This week", MONDAY.plusDays(6), "10:00", "11:00");
            added("Next week", MONDAY.plusDays(7), "10:00", "11:00");

            assertEquals(List.of("This week"), names(calendar.getSameWeekEvents(MONDAY)));
        }

        @Test
        void reloadPicksUpEventsRemovedByDeletingATask() throws Exception {
            TaskService tasks = new TaskService(conn);
            Task task = new Task("Report");
            tasks.addTask(task);
            TaskEvent booked = new TaskEvent(task.getId(), "Report", MONDAY, LocalTime.of(10, 0), LocalTime.of(11, 0));
            calendar.addEvent(booked);

            tasks.deleteTask(task);
            calendar.reload();

            assertNull(calendar.getEventById(booked.getId()));
        }
    }

    @Nested
    class RoutineConflicts {
        private Routine routine;
        private RoutineElement study;

        @BeforeEach
        void createRoutine() throws Exception {
            routine = routines.createRoutine("Uni", 1, MONDAY);
            study = routines.createRoutineElement("Study");
            assign(Weekday.MON, 1, "10:00", "12:00");
            routines.setCurrentViewedRoutine(routine);
        }

        private void assign(Weekday day, int week, String start, String end) throws ConflictingTimeSpecsException {
            routines.assignRoutineElement(routine, study,
                    new RoutineTimeSpec(LocalTime.parse(start), LocalTime.parse(end), day, week));
        }

        private RoutineEventConflict resolve(Event event, REConflictResolvement resolvement) {
            RoutineEventConflict conflict = new RoutineEventConflict(routine.getId(), event.getId(), resolvement);
            calendar.addConflict(conflict);
            return conflict;
        }

        @Test
        void overlappingEventIsReportedWithEveryElementItHits() throws Exception {
            assign(Weekday.MON, 1, "13:00", "14:00");
            Event a = added("A", MONDAY, "11:00", "13:30");

            ElementTimePairEventConflict found = calendar.checkRoutineEventConflits(routine);

            assertSame(a, found.event());
            assertSame(routine, found.routine());
            assertEquals(2, found.pairs().size());
        }

        @Test
        void touchingAnElementIsNotAConflict() throws Exception {
            added("A", MONDAY, "12:00", "13:00");

            assertNull(calendar.checkRoutineEventConflits(routine));
        }

        @Test
        void eventsBeforeTheStartDateAreIgnored() throws Exception {
            added("A", MONDAY.minusWeeks(1), "11:00", "13:00");

            assertNull(calendar.checkRoutineEventConflits(routine));
        }

        @Test
        void noRoutineEventsAreShownBeforeTheStartDate() throws Exception {
            routines.editRoutineStartDate(routine, MONDAY.plusDays(2));
            added("A", MONDAY, "11:00", "13:00");
            calendar.checkRoutineEventConflits(routine);

            assertEquals(List.of("A"), names(calendar.getSameWeekEvents(MONDAY)));
        }

        @Test
        void theCycleRepeatsEveryWeekCountWeeks() throws Exception {
            routines.editRoutineWeekCount(routine, 2);

            assertEquals(List.of("Study"), names(calendar.getSameWeekEvents(MONDAY)));
            assertTrue(calendar.getSameWeekEvents(MONDAY.plusWeeks(1)).isEmpty());
            assertEquals(List.of("Study"), names(calendar.getSameWeekEvents(MONDAY.plusWeeks(2))));

            added("Off week", MONDAY.plusWeeks(1), "10:00", "11:00");
            assertNull(calendar.checkRoutineEventConflits(routine));
            added("On week", MONDAY.plusWeeks(2), "10:00", "11:00");
            assertEquals("On week", calendar.checkRoutineEventConflits(routine).event().getName());
        }

        @Test
        void routineEventsFallOnTheRightDateForAnyDayOfTheWeek() {
            Event projected = calendar.getSameWeekEvents(MONDAY.plusDays(4)).getFirst();

            RoutineEvent routineEvent = assertInstanceOf(RoutineEvent.class, projected);
            assertEquals(MONDAY, routineEvent.getDate());
            assertEquals(routine.getId(), routineEvent.getRoutineId());
            assertEquals(study.getId(), routineEvent.getRoutineElementId());
        }

        @Test
        void aResolvedConflictIsNotReportedAgain() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            resolve(a, EVENT);

            assertNull(calendar.checkRoutineEventConflits(routine));
        }

        @Test
        void unresolvedConflictsAreReportedOneAtATime() throws Exception {
            Event a = added("A", MONDAY, "10:00", "11:00");
            Event b = added("B", MONDAY, "11:00", "12:00");

            assertSame(a, calendar.checkRoutineEventConflits(routine).event());
            resolve(a, EVENT);
            assertSame(b, calendar.checkRoutineEventConflits(routine).event());
        }

        @Test
        void keepEventHidesTheElement() throws Exception {
            resolve(added("A", MONDAY, "11:00", "13:00"), EVENT);

            assertEquals(List.of("A"), names(calendar.getSameWeekEvents(MONDAY)));
        }

        @Test
        void keepElementsHidesTheEvent() throws Exception {
            resolve(added("A", MONDAY, "11:00", "13:00"), ROUTINE);

            assertEquals(List.of("Study"), names(calendar.getSameWeekEvents(MONDAY)));
        }

        @Test
        void anEventStaysVisibleWhenTheElementItLostToIsHidden() throws Exception {
            Event kept = added("Kept", MONDAY, "10:00", "11:00");
            Event lost = added("Lost", MONDAY, "11:00", "12:00");
            resolve(kept, EVENT);
            resolve(lost, ROUTINE);

            assertEquals(List.of("Kept", "Lost"), names(calendar.getSameWeekEvents(MONDAY)));
        }

        @Test
        void aStaleDecisionIsDroppedOnTheNextCheck() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            resolve(a, ROUTINE);
            calendar.updateEvent(a, "A", LocalTime.of(14, 0), LocalTime.of(15, 0), MONDAY);

            assertNull(calendar.checkRoutineEventConflits(routine));

            assertNull(calendar.getEventConflict(a, routine));
            assertTrue(new CalendarService(routines, conn).getRoutineConflicts(routine).isEmpty());
        }

        @Test
        void aDroppedConflictCanBeResolvedAgain() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            calendar.removeConflict(resolve(a, EVENT));

            resolve(a, ROUTINE);

            CalendarService restarted = new CalendarService(routines, conn);
            assertEquals(ROUTINE, restarted.getRoutineConflicts(routine).getFirst().getResolvement());
        }

        @Test
        void changingAResolvementIsPersisted() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            RoutineEventConflict conflict = resolve(a, EVENT);

            calendar.changeConflictResolvement(conflict, ROUTINE);

            CalendarService restarted = new CalendarService(routines, conn);
            assertEquals(ROUTINE, restarted.getRoutineConflicts(routine).getFirst().getResolvement());
        }

        @Test
        void changingAnUnknownConflictIsRejected() {
            RoutineEventConflict stranger = new RoutineEventConflict(routine.getId(), 999, EVENT);

            assertThrows(IllegalArgumentException.class,
                    () -> calendar.changeConflictResolvement(stranger, ROUTINE));
        }

        @Test
        void aFailedResolvementChangeIsRolledBack() throws Exception {
            RoutineEventConflict conflict = resolve(added("A", MONDAY, "11:00", "13:00"), EVENT);
            TestDb.execute(conn, "UPDATE event_routine_conflicts SET deleted_at = '2026-01-01T00:00:00'");

            assertThrows(IllegalArgumentException.class,
                    () -> calendar.changeConflictResolvement(conflict, ROUTINE));

            assertEquals(EVENT, conflict.getResolvement());
        }

        @Test
        void decisionsBelongToASingleRoutine() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            resolve(a, EVENT);
            Routine other = routines.createRoutine("Other", 1, MONDAY);
            routines.assignRoutineElement(other, study,
                    new RoutineTimeSpec(LocalTime.of(10, 0), LocalTime.of(12, 0), Weekday.MON, 1));

            assertTrue(calendar.getRoutineConflicts(other).isEmpty());
            assertSame(a, calendar.checkRoutineEventConflits(other).event());
            assertEquals(1, calendar.getRoutineConflicts(routine).size());
        }

        @Test
        void deletingAnEventRemovesItsDecisions() throws Exception {
            Event a = added("A", MONDAY, "11:00", "13:00");
            resolve(a, EVENT);

            calendar.deleteEvent(a);

            assertTrue(calendar.getRoutineConflicts(routine).isEmpty());
        }

        @Test
        void currentRoutineFollowsTheRoutineService() {
            assertSame(routine, calendar.getCurrentRoutine());
        }
    }
}
