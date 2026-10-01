package util;

import java.time.LocalTime;

public interface TimeSpec {
    LocalTime startTime();
    LocalTime endTime();
    Weekday weekday();
}
