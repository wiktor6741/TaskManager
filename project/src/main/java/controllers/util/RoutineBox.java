package controllers.util;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import model.RoutineElement;
import util.ElementTimePair;
import util.RoutineTimeSpec;
import util.Weekday;

import java.time.Duration;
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
