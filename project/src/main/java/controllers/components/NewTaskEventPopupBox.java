package controllers.components;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import model.CalendarService;
import model.Task;
import model.TaskEvent;

import java.time.LocalTime;


public class NewTaskEventPopupBox extends CalendarServicePopupBox {
    private final Task task;
    private final DatePicker datePicker;
    private final ComboBox<Integer> startHourComboBox;
    private final ComboBox<Integer> startMinuteComboBox;
    private final ComboBox<Integer> endHourComboBox;
    private final ComboBox<Integer> endMinuteComboBox;
    private final Button saveButton;
    private final Button cancelButton;
    private final Label errorLabel;
    private Runnable onSave;
    private Runnable onCancel;

    public NewTaskEventPopupBox(CalendarService calendarService, Task task) {
        super(calendarService);
        this.task = task;
        datePicker = new DatePicker();
        startHourComboBox = new ComboBox<>();
        startMinuteComboBox = new ComboBox<>();
        endHourComboBox = new ComboBox<>();
        endMinuteComboBox = new ComboBox<>();
        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        errorLabel = new Label();
        errorLabel.getStyleClass().add("error-message-label");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        for (int h = 0; h < 24; h++) {
            startHourComboBox.getItems().add(h);
            endHourComboBox.getItems().add(h);
        }

        for (int m = 0; m < 60; m += 5){
            startMinuteComboBox.getItems().add(m);
            endMinuteComboBox.getItems().add(m);
        }

        Label taskLabel = new Label("Task: ");
        Label taskNameLabel = new Label(task.getName());
        HBox taskHBox = new HBox(taskLabel, taskNameLabel);
        taskHBox.setAlignment(Pos.CENTER_LEFT);
        taskHBox.setSpacing(5);

        Label dateLabel = new Label("Date: ");
        HBox dateHBox = new HBox(dateLabel, datePicker);
        dateHBox.setAlignment(Pos.CENTER_LEFT);
        dateHBox.setSpacing(5);

        Label startLabel = new Label("Start:");
        HBox startHbox = new HBox(startLabel, startHourComboBox, new Label(":"), startMinuteComboBox);
        startHbox.setAlignment(Pos.CENTER_LEFT);
        startHbox.setSpacing(5);

        Label endLabel = new Label("End:");
        HBox endHbox = new HBox(endLabel, endHourComboBox,  new Label(":"),  endMinuteComboBox);
        endHbox.setAlignment(Pos.CENTER_LEFT);
        endHbox.setSpacing(5);

        HBox buttonHbox = new HBox(saveButton, cancelButton);
        buttonHbox.setSpacing(10);

        saveButton.setOnMouseClicked(e -> handleSaveButton());
        cancelButton.setOnMouseClicked(e -> handleCancelButton());

        Region spacer = new Region();
        setVgrow(spacer, Priority.ALWAYS);

        getChildren().addAll(taskHBox, dateHBox, startHbox, endHbox, spacer, buttonHbox, errorLabel);
        setSpacing(10);
    }

    public void handleCancelButton(){
        if (onCancel != null) onCancel.run();
    }

    private void handleSaveButton(){
        try {
            if (startHourComboBox.getValue() == null || startMinuteComboBox.getValue() == null
                    || endHourComboBox.getValue() == null || endMinuteComboBox.getValue() == null) {
                throw new IllegalArgumentException("Please specify all fields");
            }

            calendarService.addEvent(new TaskEvent(task.getId(), task.getName(), datePicker.getValue(),
                    LocalTime.of(startHourComboBox.getValue(), startMinuteComboBox.getValue()),
                    LocalTime.of(endHourComboBox.getValue(), endMinuteComboBox.getValue())));
            if (onSave != null) {
                onSave.run();
            }
        }
        catch (Exception e) {
            errorLabel.setVisible(true);
            errorLabel.setManaged(true);
            errorLabel.setText(e.getMessage());
        }
    }

    public void setOnCancel(Runnable onCancel) {
        this.onCancel = onCancel;
    }

    public void setOnSave(Runnable onSave){
        this.onSave = onSave;
    }
}
