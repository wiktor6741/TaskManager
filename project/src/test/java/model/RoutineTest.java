package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import util.RoutineTimeSpec;
import util.Weekday;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class RoutineTest {
    private Routine routine;
    private final RoutineElement gym = new RoutineElement("Gym");
    private RoutineTimeSpec monday;

    private static RoutineTimeSpec spec(String start, String end, Weekday day, int week) {
        return new RoutineTimeSpec(LocalTime.parse(start), LocalTime.parse(end), day, week);
    }

    @BeforeEach
    void setUp() {
        routine = new Routine(2, LocalDate.of(2026, 3, 2), "Uni");
        monday = spec("10:00", "12:00", Weekday.MON, 1);
        routine.addElement(gym, monday);
    }

    @Test
    void acceptsAFreeSlot() {
        assertTrue(routine.validateTimeSpec(spec("12:00", "13:00", Weekday.MON, 1)).isValid());
        assertTrue(routine.validateTimeSpec(spec("10:00", "12:00", Weekday.MON, 2)).isValid());
    }

    @Test
    void rejectsAnOverlappingSlot() {
        assertFalse(routine.validateTimeSpec(spec("11:00", "13:00", Weekday.MON, 1)).isValid());
    }

    @Test
    void rejectsEmptyOrReversedSlots() {
        assertFalse(routine.validateTimeSpec(spec("14:00", "14:00", Weekday.MON, 1)).isValid());
        assertFalse(routine.validateTimeSpec(spec("15:00", "14:00", Weekday.MON, 1)).isValid());
    }

    @Test
    void changingASlotIgnoresTheSlotBeingReplaced() {
        assertTrue(routine.validateTimeSpecChange(monday, spec("10:30", "12:30", Weekday.MON, 1)).isValid());
    }

    @Test
    void changingASlotStillRejectsOtherOverlaps() {
        routine.addElement(gym, spec("13:00", "14:00", Weekday.MON, 1));

        assertFalse(routine.validateTimeSpecChange(monday, spec("12:30", "13:30", Weekday.MON, 1)).isValid());
    }

    @Test
    void filtersElementsByWeekAndDay() {
        routine.addElement(gym, spec("10:00", "12:00", Weekday.TUE, 1));
        routine.addElement(gym, spec("10:00", "12:00", Weekday.MON, 2));

        assertEquals(3, routine.getAllPairs().size());
        assertEquals(2, routine.getWeek(1).size());
        assertEquals(1, routine.getDay(Weekday.MON, 1).size());
        assertTrue(routine.getWeek(3).isEmpty());
    }

    @Test
    void deletesAnElementByAnEqualTimeSpec() {
        routine.deleteElement(spec("10:00", "12:00", Weekday.MON, 1));

        assertTrue(routine.getAllPairs().isEmpty());
    }

    @Test
    void weekCountMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> routine.setWeekCount(0));
    }

    @Test
    void growingTheCycleKeepsElements() {
        routine.setWeekCount(4);

        assertEquals(4, routine.getWeekCount());
        assertEquals(1, routine.getAllPairs().size());
    }

    @Test
    void shrinkingTheCycleDropsElementsInRemovedWeeks() {
        for (Weekday day : Weekday.values()) {
            routine.addElement(gym, spec("15:00", "16:00", day, 2));
        }

        routine.setWeekCount(1);

        assertEquals(1, routine.getAllPairs().size());
    }

    @Test
    void changingASlotRejectsReversedTimes() {
        assertFalse(routine.validateTimeSpecChange(monday, spec("12:00", "10:00", Weekday.MON, 1)).isValid());
    }
}
