package model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class TaskEvent extends Event{
    private final int taskId;

    public TaskEvent(int taskId, String name, LocalDate date, LocalTime startTime, LocalTime endTime) {
        super(name, date,  startTime, endTime);
        this.taskId = taskId;
    }

    public int getTaskId() {
        return taskId;
    }
}
