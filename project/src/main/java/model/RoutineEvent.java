package model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class RoutineEvent extends Event {
    private final int routineId;
    private final int routineElementId;
    public RoutineEvent(String name, LocalDate date, LocalTime startTime, LocalTime endTime, int routineId, int routineElementId) {
        super(name, date, startTime, endTime);
        this.routineId = routineId;
        this.routineElementId = routineElementId;
    }

    public int getRoutineId() {
        return routineId;
    }

    public int getRoutineElementId() {
        return routineElementId;
    }
}
