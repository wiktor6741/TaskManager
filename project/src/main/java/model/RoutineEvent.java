package model;

import java.time.LocalDateTime;

public class RoutineEvent extends Event {
    private final int routineId;
    private final int routineElementId;
    public RoutineEvent(String name, LocalDateTime startTime, LocalDateTime endTime, int routineId, int routineElementId) {
        super(name, startTime, endTime);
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
