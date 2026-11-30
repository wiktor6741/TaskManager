package controllers.components;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import model.CalendarService;
import util.ElementTimePair;
import util.ElementTimePairEventConflict;
import util.REConflictResolvement;
import util.RoutineEventConflict;


public class ConfilctPromptPopupBox extends CalendarServicePopupBox {
    private final ElementTimePairEventConflict conflict;
    private Runnable onPick;

    public ConfilctPromptPopupBox(CalendarService calendarService, ElementTimePairEventConflict conflict) {
        super(calendarService);
        this.conflict = conflict;

        Label eventNameLabel = new Label("Event " + conflict.event().getName());
        Label eventTimeLabel = new Label("At " + conflict.event().getDate() + " " + conflict.event().getStartTime() + " - " +
                conflict.event().getEndTime());
        Label conflicsWithLabel = new Label("Conflicts with following routine elements: ");
        VBox content = new VBox();
        ScrollPane pairsScrollPane = new ScrollPane(content);
        for (ElementTimePair pair : conflict.pairs()){
            Label pairLabel = new Label(pair.element().getName() + " " + pair.timeSpec().startTime() +
                    " - " + pair.timeSpec().endTime());
            content.getChildren().add(pairLabel);
        }

        Button keepEventButton = new Button("Keep event");
        keepEventButton.setOnMouseClicked(e -> handleKeepEventButton());
        Button keepElementsButton = new Button("Keep elements");
        keepElementsButton.setOnMouseClicked(e -> handleKeepElementsButton());
        HBox buttonHbox = new HBox(keepEventButton, keepElementsButton);
        buttonHbox.setSpacing(10);

        Region spacer = new Region();
        setVgrow(spacer, Priority.ALWAYS);

        Label disclaimerLabel = new Label("The scope of this resolvement is this routine only and will be available for change");
        disclaimerLabel.setStyle("-fx-font-size: 9px;");

        getChildren().addAll(eventNameLabel, eventTimeLabel, conflicsWithLabel, pairsScrollPane, spacer, buttonHbox, disclaimerLabel);
    }

    public void setOnPick(Runnable onPick){
        this.onPick = onPick;
    }

    public void handleKeepEventButton(){
        calendarService.addConflict(new RoutineEventConflict(conflict.routine().getId(), conflict.event().getId(),
                REConflictResolvement.EVENT));

        if (onPick != null) {
            onPick.run();
        }
    }

    public void handleKeepElementsButton(){
        calendarService.addConflict(new RoutineEventConflict(conflict.routine().getId(), conflict.event().getId(),
                REConflictResolvement.ROUTINE));

        if (onPick != null) {
            onPick.run();
        }
    }
}
