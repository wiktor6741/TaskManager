package model;

import java.time.LocalDateTime;

public class TaskEvent extends Event{
    private final int taskId;

    public TaskEvent(int taskId, String name, LocalDateTime startTime, LocalDateTime endTime) {
        super(name, startTime, endTime);
        this.taskId = taskId;
    }

    public int getTaskId() {
        return taskId;
    }
}
