package controllers.components;

import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import model.RoutineService;

import java.time.LocalDate;

public abstract class RoutinePopupBox extends RoutineServicePopupBox {
    protected final TextField nameTextField;
    protected final ComboBox<Integer> weekCountComboBox;
    protected final Button saveButton, cancelButton;
    protected final HBox buttonHBox;
    protected final DatePicker startDatePicker;
    protected Runnable onCancel;
    protected Label errorLabel;
    public RoutinePopupBox(RoutineService routineService){
        super(routineService);

        nameTextField = new TextField();
        weekCountComboBox = new ComboBox<>();
        HBox nameHBox = new HBox(new Label("Name: "), nameTextField);
        HBox weekCountHBox = new HBox(new Label("Week Count: "), weekCountComboBox);
        for (int i = 1; i <= 10; i++) {
            weekCountComboBox.getItems().add(i);
        }
        weekCountComboBox.setValue(1);


        startDatePicker = new DatePicker();
        startDatePicker.setValue(LocalDate.now());
        HBox startDateHBox = new HBox(new Label("Start Date: "), startDatePicker);

        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        buttonHBox = new HBox(saveButton, cancelButton);
        buttonHBox.setSpacing(5);

        errorLabel = new Label();
        errorLabel.getStyleClass().add("error-message-label");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        Region spacer = new Region();
        setVgrow(spacer, Priority.ALWAYS);

        getChildren().addAll(nameHBox, weekCountHBox, startDateHBox, spacer, errorLabel, buttonHBox);
        setSpacing(10);

        cancelButton.setOnMouseClicked(e -> {if (onCancel != null )onCancel.run();});
        saveButton.setOnMouseClicked(e -> handleSaveButton());
    }

    public void setOnCancel(Runnable onCancel){
        this.onCancel = onCancel;
    }

    protected abstract void handleSaveButton();
}
