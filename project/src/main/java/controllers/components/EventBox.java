package controllers.components;

import model.Event;
import model.RoutineEvent;
import model.TaskEvent;
import util.Weekday;

import java.time.LocalTime;
import java.util.function.Consumer;

public class EventBox extends CalendarBox{
    private  Consumer<Event> onClick;
    private final Event event;
    public EventBox(Event event, double computedHeight) {
        this.event = event;
        super(computedHeight, event.getName(), event);
        setOnMouseClicked(e -> { if (onClick != null) {onClick.accept(event); }});
        if (event instanceof RoutineEvent) {
            getStyleClass().add("routine-box");
        }
        else if (event instanceof TaskEvent){
            getStyleClass().add("calendar-task-box");
        }
        else {
            getStyleClass().add("calendar-box");
        }
    }

    public void setOnClick(Consumer<Event> onClick){
        this.onClick = onClick;
    }

    public Weekday getWeekday(){
        return event.weekday();
    }

    public LocalTime getStart(){
        return event.startTime();
    }

    public LocalTime getEnd(){
        return event.endTime();
    }
}
