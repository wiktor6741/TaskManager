package controllers.components;

import util.ElementTimePair;
import util.Weekday;

import java.time.LocalTime;
import java.util.function.Consumer;

public class RoutineBox extends CalendarBox {
    private Consumer<ElementTimePair> onClick;
    private final ElementTimePair pair;
    public RoutineBox(ElementTimePair pair, double computedHeight){
        this.pair = pair;
        super(computedHeight, pair.element().getName(), pair.timeSpec());
        setOnMouseClicked(e -> { if (onClick != null) {onClick.accept(pair); }});
        getStyleClass().add("routine-box");
    }

    public void setOnClick(Consumer<ElementTimePair> onClick){
        this.onClick = onClick;
    }

    public Weekday getWeekday(){
        return pair.timeSpec().weekday();
    }

    public LocalTime getStart(){
        return pair.timeSpec().startTime();
    }

    public LocalTime getEnd(){
        return pair.timeSpec().endTime();
    }
}
