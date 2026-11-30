package controllers.components;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import model.CalendarService;
import model.Event;
import model.RoutineEvent;
import model.TaskEvent;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class EventPopupBox extends CalendarServicePopupBox {
    private final Event event;
    private final TextField eventNameTextField;
    private final DatePicker datePicker;
    private final ComboBox<Integer> startHourComboBox;
    private final ComboBox<Integer> startMinuteComboBox;
    private final ComboBox<Integer> endHourComboBox;
    private final ComboBox<Integer> endMinuteComboBox;
    private final Label eventNameLabel;
    private final Label timeLabel;
    private final Label dayLabel;
    private final Button saveButton;
    private final Button cancelButton;
    private final Button editButton;
    private final Button deleteButton;
    private final Label errorLabel;
    private final List<Node> infoNodes;
    private final List<Node> editNodes;
    private Runnable onSave;
    private Runnable onDelete;

    public EventPopupBox(CalendarService calendarService, Event event) {
        super(calendarService);
        this.event = event;
        eventNameTextField = new TextField();
        datePicker = new DatePicker();
        startHourComboBox = new ComboBox<>();
        startMinuteComboBox = new ComboBox<>();
        endHourComboBox = new ComboBox<>();
        endMinuteComboBox = new ComboBox<>();

        eventNameLabel = new Label();
        timeLabel = new Label();
        timeLabel.getStyleClass().add("label-small");
        dayLabel = new Label();
        dayLabel.getStyleClass().add("label-small");

        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        editButton = new Button("Edit");
        deleteButton = new Button("Delete");

        saveButton.setOnMouseClicked(e -> handleSaveButton());
        cancelButton.setOnMouseClicked(e -> toggleInfoMode());
        editButton.setOnMouseClicked(e -> toggleEditMode());
        deleteButton.setOnMouseClicked(e -> handleDeleteButton());

        errorLabel = new Label();
        errorLabel.getStyleClass().add("error-message-label");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);

        for (int h = 0; h < 24; h++) {
            startHourComboBox.getItems().add(h);
            endHourComboBox.getItems().add(h);
        }

        for (int m = 0; m < 60; m += 5){
            startMinuteComboBox.getItems().add(m);
            endMinuteComboBox.getItems().add(m);
        }


        setValues();

        HBox startTimeHBox = new HBox(startHourComboBox, new Label(":"), startMinuteComboBox);
        startTimeHBox.setSpacing(5);
        HBox endTimeHBox = new HBox(endHourComboBox, new Label(":"), endMinuteComboBox);
        endTimeHBox.setSpacing(5);
        HBox buttonHBox = new HBox(editButton, deleteButton, saveButton, cancelButton);
        buttonHBox.setStyle("-fx-spacing: 10");

        infoNodes = new ArrayList<>(List.of(eventNameLabel, timeLabel, dayLabel, editButton, deleteButton));
        editNodes = new ArrayList<>(List.of(eventNameTextField, startTimeHBox, endTimeHBox, datePicker, saveButton, cancelButton));

        Region spacer = new Region();
        setVgrow(spacer, Priority.ALWAYS);

        getChildren().addAll(eventNameLabel, timeLabel, dayLabel, eventNameTextField, startTimeHBox, endTimeHBox,
                datePicker, spacer, errorLabel, buttonHBox);

        if (event instanceof TaskEvent) {
            // a task event always carries its task's name
            editNodes.remove(eventNameTextField);
            getChildren().remove(eventNameTextField);
        }

        if (event instanceof RoutineEvent) {
            getChildren().removeAll(buttonHBox);
            Label routineLabel = new Label("From routine " + calendarService.getCurrentRoutine().getName());
            routineLabel.getStyleClass().add("label-small");
            getChildren().add(getChildren().indexOf(dayLabel) + 1, routineLabel);
        }
        toggleInfoMode();
    }

    private void toggleEditMode(){
        setSpacing(10);
        for (Node n : editNodes){
            n.setVisible(true);
            n.setManaged(true);
        }
        for (Node n : infoNodes){
            n.setVisible(false);
            n.setManaged(false);
        }
    }

    private void toggleInfoMode(){
        setSpacing(-10);
        for (Node n : editNodes){
            n.setVisible(false);
            n.setManaged(false);
        }
        for (Node n : infoNodes){
            n.setVisible(true);
            n.setManaged(true);
        }
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void handleSaveButton() {
        String newName = (event instanceof TaskEvent) ? event.getName() : eventNameTextField.getText();
        LocalDate newDate = datePicker.getValue();
        LocalTime newStartTime = LocalTime.of(startHourComboBox.getValue(), startMinuteComboBox.getValue());
        LocalTime newEndTime = LocalTime.of(endHourComboBox.getValue(), endMinuteComboBox.getValue());

        try {
            calendarService.updateEvent(event, newName, newStartTime, newEndTime, newDate);
            setValues();
            if (onSave != null) {
                onSave.run();
            }
        } catch (Exception e) {
            System.out.println("event popup save error ");
            errorLabel.setManaged(true);
            errorLabel.setVisible(true);
            errorLabel.setText(e.getMessage());
        }
    }

    private void handleDeleteButton() {
        calendarService.deleteEvent(event);
        if (onDelete != null) {
            onDelete.run();
        }
    }

    private void setValues() {
        eventNameLabel.setText(event.getName());
        timeLabel.setText(event.getStartTime().toString() + " - " + event.getEndTime().toString());
        dayLabel.setText(event.weekday().toString() + " " + event.getDate());
        eventNameTextField.setText(event.getName());
        datePicker.setValue(event.getDate());
        startHourComboBox.setValue(event.getStartTime().getHour());
        startMinuteComboBox.setValue(event.getStartTime().getMinute());
        endHourComboBox.setValue(event.getEndTime().getHour());
        endMinuteComboBox.setValue(event.getEndTime().getMinute());
    }

    public void setOnSave(Runnable onSave) {
        this.onSave = onSave;
    }

    public void setOnDelete(Runnable onDelete) {
        this.onDelete = onDelete;
    }
}
