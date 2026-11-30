package util;

import model.RoutineElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UtilTest {

    private static RoutineTimeSpec spec(String start, String end, Weekday day, int week) {
        return new RoutineTimeSpec(LocalTime.parse(start), LocalTime.parse(end), day, week);
    }

    @ParameterizedTest(name = "{0}-{1} against 10:00-12:00 overlaps: {2}")
    @CsvSource({
            "08:00, 09:00, false",
            "08:00, 10:00, false",
            "12:00, 13:00, false",
            "09:00, 10:05, true",
            "11:55, 13:00, true",
            "10:00, 12:00, true",
            "10:30, 11:00, true",
            "09:00, 13:00, true"
    })
    void timeSpecOverlap(String start, String end, boolean expected) {
        RoutineTimeSpec base = spec("10:00", "12:00", Weekday.MON, 1);
        RoutineTimeSpec other = spec(start, end, Weekday.MON, 1);

        assertEquals(expected, base.isConflicting(other));
        assertEquals(expected, other.isConflicting(base));
    }

    @Test
    void timeSpecsOnDifferentDaysOrWeeksNeverOverlap() {
        RoutineTimeSpec base = spec("10:00", "12:00", Weekday.MON, 1);

        assertFalse(base.isConflicting(spec("10:00", "12:00", Weekday.TUE, 1)));
        assertFalse(base.isConflicting(spec("10:00", "12:00", Weekday.MON, 2)));
    }

    @Test
    void equalTimeSpecsShareEqualityAndHash() {
        RoutineTimeSpec a = spec("10:00", "12:00", Weekday.MON, 1);
        RoutineTimeSpec b = spec("10:00", "12:00", Weekday.MON, 1);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, spec("10:00", "12:05", Weekday.MON, 1));
    }

    @Test
    void weekdayConvertsToAndFromDayOfWeek() {
        for (DayOfWeek day : DayOfWeek.values()) {
            Weekday weekday = Weekday.from(day);
            assertEquals(day, weekday.toDayOfWeek());
            assertEquals(day.getValue() - 1, weekday.toInt());
        }
    }

    @Test
    void weekdayParsesItsOwnStringForm() {
        for (Weekday weekday : Weekday.values()) {
            assertEquals(weekday, Weekday.parse(weekday.toString()));
        }
        assertThrows(IllegalArgumentException.class, () -> Weekday.parse("MONDAY"));
    }

    @ParameterizedTest(name = "{0} minutes -> {1}")
    @CsvSource({"0, 0 min", "45, 45 min", "60, 1 h", "135, 2 h 15 min", "1500, 25 h"})
    void durationFormatting(long minutes, String expected) {
        assertEquals(expected, DurationStringFormatter.formatDuration(Duration.ofMinutes(minutes)));
    }

    @Test
    void missingOrNegativeDurationFormatsAsZero() {
        assertEquals("0m", DurationStringFormatter.formatDuration(null));
        assertEquals("0m", DurationStringFormatter.formatDuration(Duration.ofMinutes(-5)));
    }

    @Test
    void elementTimePairsSortByStartTime() {
        RoutineElement element = new RoutineElement("Gym");
        List<ElementTimePair> pairs = new ArrayList<>(List.of(
                new ElementTimePair(element, spec("14:00", "15:00", Weekday.MON, 1)),
                new ElementTimePair(element, spec("08:00", "09:00", Weekday.MON, 1))));

        pairs.sort(null);

        assertEquals(LocalTime.of(8, 0), pairs.getFirst().timeSpec().startTime());
    }

    @Test
    void sortingModesHaveReadableNames() {
        assertEquals("Priority", SortingMode.PRIORITY.toString());
        assertEquals("Deadline -> Priority", SortingMode.DEADLINE_THEN_PRIORITY.toString());
    }
}
