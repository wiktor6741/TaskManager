package util;

import model.Routine;

import java.time.LocalTime;

public record RoutineTimeSpec(LocalTime startTime, LocalTime endTime, Weekday weekday, int weekNum) implements TimeSpec {
    public boolean isConflicting(RoutineTimeSpec other) {
            return other.weekday == this.weekday && other.weekNum == this.weekNum &&
                    other.endTime().toSecondOfDay() > this.startTime.toSecondOfDay() &&
                    other.startTime.toSecondOfDay() < this.endTime.toSecondOfDay();
    }

    public String toString(){
        return weekday.toString() + " " + startTime.toString() + " - " + endTime.toString() + " week " + weekNum;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof RoutineTimeSpec other)) return false;
        return weekday == other.weekday && weekNum == other.weekNum
                && startTime.equals(other.startTime) && endTime.equals(other.endTime);
    }
}
