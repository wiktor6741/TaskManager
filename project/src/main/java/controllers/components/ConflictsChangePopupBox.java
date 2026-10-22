package controllers.components;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import model.CalendarService;
import model.Event;
import model.Routine;
import util.REConflictResolvement;
import util.RoutineEventConflict;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ConflictsChangePopupBox extends CalendarServicePopupBox {
    private final Map<RoutineEventConflict, CheckBox> keepEventCheckBoxes = new LinkedHashMap<>();
    private final Button saveButton;
    private final Button cancelButton;
    private final Label errorLabel;
    private Runnable onSave;
    private Runnable onCancel;

    private record ConflictRow(RoutineEventConflict conflict, Event event) {}

    public ConflictsChangePopupBox(CalendarService calendarService, Routine routine) {
        super(calendarService);

        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        saveButton.setOnMouseClicked(e -> handleSaveButton());
        cancelButton.setOnMouseClicked(e -> handleCancelButton());

        errorLabel = new Label();
        errorLabel.getStyleClass().add("error-message-label");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        List<ConflictRow> rows = new ArrayList<>();
        for (RoutineEventConflict conflict : calendarService.getRoutineConflicts(routine)) {
            Event event = calendarService.getEventById(conflict.getEventId());
            if (event != null) {
                rows.add(new ConflictRow(conflict, event));
            }
        }
        rows.sort(Comparator.comparing((ConflictRow row) -> row.event().getDate())
                .thenComparing(row -> row.event().getStartTime()));

        VBox content = new VBox();
        content.setSpacing(10);
        content.setPadding(new Insets(0, 10, 0, 0));
        for (ConflictRow row : rows) {
            content.getChildren().add(buildConflictRow(row.conflict(), row.event()));
        }

        if (rows.isEmpty()) {
            content.getChildren().add(new Label("No conflicts for this routine"));
            saveButton.setDisable(true);
        }

        ScrollPane conflictsScrollPane = new ScrollPane(content);
        conflictsScrollPane.setFitToWidth(true);
        setVgrow(conflictsScrollPane, Priority.ALWAYS);

        Label titleLabel = new Label("Conflicts of " + routine.getName());

        HBox buttonHBox = new HBox(saveButton, cancelButton);
        buttonHBox.setSpacing(10);

        getChildren().addAll(titleLabel, conflictsScrollPane, errorLabel, buttonHBox);
        setSpacing(10);
    }

    private HBox buildConflictRow(RoutineEventConflict conflict, Event event) {
        Label nameLabel = new Label(event.getName());
        Label whenLabel = new Label(event.weekday() + " " + event.getDate() + "  " + event.getStartTime() + " - " + event.getEndTime());
        whenLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: 400;");
        VBox infoVBox = new VBox(nameLabel, whenLabel);

        CheckBox keepEventCheckBox = new CheckBox("Keep event");
        CheckBox keepElementsCheckBox = new CheckBox("Keep elements");
        keepEventCheckBox.setSelected(conflict.getResolvement() == REConflictResolvement.EVENT);
        keepElementsCheckBox.setSelected(conflict.getResolvement() == REConflictResolvement.ROUTINE);

        // onAction only fires on user clicks, so these exclude each other without listeners re-triggering,
        // and clicking the checked box again re-checks it so exactly one stays selected
        keepEventCheckBox.setOnAction(e -> {
            keepEventCheckBox.setSelected(true);
            keepElementsCheckBox.setSelected(false);
        });
        keepElementsCheckBox.setOnAction(e -> {
            keepElementsCheckBox.setSelected(true);
            keepEventCheckBox.setSelected(false);
        });
        keepEventCheckBoxes.put(conflict, keepEventCheckBox);

        VBox choiceVBox = new VBox(keepEventCheckBox, keepElementsCheckBox);
        choiceVBox.setSpacing(4);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox rowHBox = new HBox(infoVBox, spacer, choiceVBox);
        rowHBox.setAlignment(Pos.CENTER_LEFT);
        rowHBox.setSpacing(10);
        return rowHBox;
    }

    private void handleCancelButton() {
        if (onCancel != null) onCancel.run();
    }

    private void handleSaveButton() {
        try {
            for (Map.Entry<RoutineEventConflict, CheckBox> entry : keepEventCheckBoxes.entrySet()) {
                REConflictResolvement resolvement = entry.getValue().isSelected() ? REConflictResolvement.EVENT : REConflictResolvement.ROUTINE;
                calendarService.changeConflictResolvement(entry.getKey(), resolvement);
            }
        } catch (RuntimeException e) {
            errorLabel.setManaged(true);
            errorLabel.setVisible(true);
            errorLabel.setText(e.getMessage());
            return;
        }

        if (onSave != null) onSave.run();
    }

    public void setOnSave(Runnable onSave) {
        this.onSave = onSave;
    }

    public void setOnCancel(Runnable onCancel) {
        this.onCancel = onCancel;
    }
}
