package util;

import model.Event;
import model.Routine;

public class RoutineEventConflict {
    private final int eventId;
    private final int  routineId;
    private REConflictResolvement resolvement;

    public RoutineEventConflict(int routineId, int eventId, REConflictResolvement resolvement){
        this.routineId = routineId;
        this.eventId = eventId;
        this.resolvement = resolvement;
    }

    public int getEventId() {
        return eventId;
    }

    public int getRoutineId() {
        return routineId;
    }

    public REConflictResolvement getResolvement() {
        return resolvement;
    }

    public void setResolvement(REConflictResolvement resolvement) {
        this.resolvement = resolvement;
    }
}
