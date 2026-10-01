package controllers.util;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import util.ElementTimePair;
import util.TimeSpec;
import util.Weekday;

import java.time.Duration;
import java.time.LocalTime;
import java.util.function.Consumer;

public abstract class CalendarBox extends VBox {
    private final Label nameLabel;
    private final double computedHeight;

    public CalendarBox(double computedHeight, String name, TimeSpec spec) {
        this.computedHeight = computedHeight;
        this.setAlignment(Pos.TOP_LEFT);
        nameLabel = new Label(name);

        this.getChildren().add(nameLabel);
        Label timeLabel = new Label(spec.startTime().toString() + " - " + spec.endTime().toString());
        timeLabel.getStyleClass().add("label-small");
        if (computedHeight >= 90) {
            this.getChildren().add(timeLabel);
        }
        if (computedHeight < 70){
            Platform.runLater(() -> smallBoxAdjustments());
        }
    }

    public void smallBoxAdjustments(){
        applyCss();
        nameLabel.setStyle("-fx-padding: 0 0 0 0");

        System.out.println(nameLabel.getStyle());
        Insets padding = getPadding();
        double currentHeight = 26 + padding.getTop() + padding.getBottom();
        System.out.println("box object: " + this);
        System.out.println("Padding: " + padding);
        System.out.println("Current height: " + currentHeight);
        if (currentHeight > computedHeight){
            if (computedHeight > 26){
                int desiredPadding = ((int) computedHeight - 26) / 2;
                setStyle(String.format("-fx-padding: %d %d %d %d", desiredPadding, (int) padding.getRight(),
                        desiredPadding, (int) padding.getLeft()));
            }
            else {
                setStyle(String.format("-fx-padding: %d %d %d %d", 0, (int) padding.getRight(),
                        0, (int) padding.getLeft()));
                int desiredFontSize = (int) (computedHeight * (17.0/26.0));
                nameLabel.setStyle(String.format("-fx-font-size: %dpx; -fx-padding: 0 0 0 0", desiredFontSize));
            }
        }
    }

    abstract public LocalTime getStart();
    abstract public LocalTime getEnd();
    abstract public Weekday getWeekday();
}
