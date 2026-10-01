package controllers;

import controllers.util.*;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Line;
import model.Event;
import model.Routine;
import model.RoutineService;
import util.ElementTimePair;
import util.OperationMode;
import util.Weekday;
import mainapp.MainApp;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class RoutineViewController {
    private RoutineService routineService;
    private mainapp.MainApp mainApp;
    @FXML
    private Pane dayColumn;
    @FXML
    private StackPane stackPane, calendarStackPane;
    private Pane hourGrid;

    @FXML
    private HBox routineHBox;

    @FXML private ScrollPane scrollPane;

    @FXML private ComboBox<Routine> routineMenuComboBox, routineComboBox;

    @FXML
    private Button weekDownButton, weekUpButton, calendarBackButton, newRoutineButton, elementButton, insertElementButton, routineEditButton,
            taskBackButton, routineMenuButton, newEventButton, dayDownButton, dayUpButton;
    @FXML
    private Label weekNumLabel;

    @FXML
    private DatePicker datePicker;

    private static final double HOUR_HEIGHT = 60;
    private static final double LABEL_WIDTH = 50;

    private OperationMode operationMode;

    private List<CalendarBox> calendarBoxes;

    @FXML
    private void initialize() {
        CalendarBackground bg = buildCalendarBackground();
        scrollPane.setContent(bg.container());
        hourGrid = bg.gridArea();
        calendarBoxes = new ArrayList<>();

        weekUpButton.setOnMouseClicked(e -> incrementWeek());
        weekDownButton.setOnMouseClicked(e -> decrementWeek());
        calendarBackButton.setOnMouseClicked(e -> {
            try {
                mainApp.loadTaskView();
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        });

        insertElementButton.setOnMouseClicked(e ->{ if (routineService.getCurrentViewedRoutine() != null){ showInsertPopup();}});
        newRoutineButton.setOnMouseClicked(e -> showNewRoutinePopup());
        routineEditButton.setOnMouseClicked(e -> { if (routineService.getCurrentViewedRoutine() != null){ showRoutineEditPopup();}});
        elementButton.setOnMouseClicked(e -> showElementPopup());
        routineMenuButton.setOnMouseClicked(e -> toggleRoutineMode());


        routineHBox.setVisible(false);
        routineHBox.setManaged(false);

        datePicker.setValue(LocalDate.now());
        datePicker.setEditable(false);
    }

    public void init(RoutineService routineService, MainApp mainApp){
        this.routineService = routineService;
        loadWeek();
        routineMenuComboBox.setItems(FXCollections.observableArrayList(routineService.getRoutineList()));
        if (routineService.getCurrentViewedRoutine() != null){
            routineMenuComboBox.setValue(routineService.getCurrentViewedRoutine());
        }
        routineMenuComboBox.setOnAction(e -> {
            System.out.println("combo box action");
            Routine selected = routineMenuComboBox.getValue();
            if (selected != null) {
                switchRoutine(selected);
            }});
        this.mainApp = mainApp;

        Event event = new Event("Nejm", LocalDate.now(), LocalTime.of(10, 30), LocalTime.of(23,  0));
        addEventBox(event);
    }

    private void loadWeek(){
        clearRoutineBoxes();
        List<ElementTimePair> pairs = routineService.getWeek();
        weekNumLabel.setText("Week " + routineService.getWeekNum());
        if (pairs != null){
            for (ElementTimePair pair : pairs){
                addRoutineBox(pair);
            }
        }
    }

    private void switchRoutine(Routine routine){
        routineService.setCurrentViewedRoutine(routine);
        loadWeek();
    }

    private void clearRoutineBoxes(){
        for (CalendarBox box : calendarBoxes){
            hourGrid.getChildren().remove(box);
        }
        calendarBoxes.clear();
    }

    private void incrementWeek(){
        routineService.incrementWeek();
        loadWeek();
    }

    private void decrementWeek(){
        routineService.decrementWeek();
        loadWeek();
    }

    private record CalendarBackground(HBox container, Pane gridArea) {}

    private CalendarBackground buildCalendarBackground() {
        HBox background = new HBox();
        background.setPrefHeight(24 * HOUR_HEIGHT);

        // --- Left: hour labels (fixed width) ---
        Pane labelColumn = new Pane();
        labelColumn.setPrefWidth(LABEL_WIDTH);
        labelColumn.setMinWidth(LABEL_WIDTH);
        labelColumn.setMaxWidth(LABEL_WIDTH);

        for (int hour = 0; hour <= 24; hour++) {
            Label label = new Label(String.format("%02d:00", hour));
            label.getStyleClass().add("hour-label");
            label.setLayoutX(5);
            label.setLayoutY(hour * HOUR_HEIGHT - 8);
            labelColumn.getChildren().add(label);
        }

        Pane gridArea = new Pane();
        HBox.setHgrow(gridArea, Priority.ALWAYS);

        for (int hour = 0; hour <= 24; hour++) {
            double y = hour * HOUR_HEIGHT;
            Line line = new Line(0, y, 0, y);
            line.endXProperty().bind(gridArea.widthProperty());
            line.getStyleClass().add("hour-line");
            gridArea.getChildren().add(line);
        }

        background.getChildren().addAll(labelColumn, gridArea);

        return new CalendarBackground(background, gridArea);
    }

    private void addRoutineBox(ElementTimePair pair) {
        LocalTime start = pair.timeSpec().startTime();
        LocalTime end = pair.timeSpec().endTime();
        double startY = timeToY(start);
        double endY = timeToY(end);
        double height = endY - startY;
        RoutineBox box = new RoutineBox(pair, height);
        paintCalendarBox(box);
        box.setOnClick(p -> {showElementPairPopup(p);});
    }

    private void addEventBox(Event event){
        LocalTime start = event.startTime();
        LocalTime end = event.endTime();
        double startY = timeToY(start);
        double endY = timeToY(end);
        double height = endY - startY;
        EventBox box = new EventBox(event, height);
        paintCalendarBox(box);
    }

    private void paintCalendarBox(CalendarBox box) {
        LocalTime start = box.getStart();
        LocalTime end = box.getEnd();
        Weekday weekday = box.getWeekday();
        double startY = timeToY(start);
        double endY = timeToY(end);
        double height = endY - startY;
        box.layoutXProperty().bind(hourGrid.widthProperty().divide(7).multiply(weekday.toInt()));
        box.setLayoutY(startY);
        box.setPrefHeight(height);
        box.setMaxHeight(height);
        box.setMinHeight(height);
        box.prefWidthProperty().bind(hourGrid.widthProperty().divide(7));
        calendarBoxes.add(box);
        hourGrid.getChildren().add(box);
    }


    private double timeToY(LocalTime time) {
        return time.toSecondOfDay() / 3600.0 * HOUR_HEIGHT;
    }

    private void showElementPairPopup(ElementTimePair pair) {
        ElementPairPopupBox popup = new ElementPairPopupBox(pair, routineService, this::loadWeek);
        showPopup(popup);
    }

    private void showInsertPopup(){
        InsertElementPopupBox popup = new InsertElementPopupBox(routineService);
        showPopup(popup);
    }

    private void showNewRoutinePopup(){
        RoutinePopupBox popup = new NewRoutinePopupBox(routineService);
        showPopup(popup);
    }

    private void showRoutineEditPopup(){
        RoutineEditPopupBox popup = new RoutineEditPopupBox(routineService);
        showPopup(popup);
    }

    private void showElementPopup(){
        ElementPopupBox popup = new ElementPopupBox(routineService);
        showPopup(popup);
    }

    private void showPopup(PopupBox popup){
        Pane overlay = new Pane();
        overlay.setStyle("-fx-background-color: rgba(0, 0, 0, 0.4);");
        overlay.setPickOnBounds(true);
        popup.setMaxSize(400, 300);
        stackPane.getChildren().addAll(overlay, popup);
        overlay.setOnMouseClicked(e -> stackPane.getChildren().removeAll(overlay, popup));
        if (popup instanceof ElementPairPopupBox){
            ((ElementPairPopupBox) popup).setOnDelete(() -> stackPane.getChildren().removeAll(overlay, popup));
        }
        if (popup instanceof InsertElementPopupBox){
            ((InsertElementPopupBox) popup).setOnCancel(() -> stackPane.getChildren().removeAll(overlay, popup));
            ((InsertElementPopupBox) popup).setOnSave(() -> {loadWeek(); stackPane.getChildren().removeAll(overlay, popup);});
        }
        if (popup instanceof RoutinePopupBox){
            popup.setMaxSize(400, 150);
            ((RoutinePopupBox) popup).setOnCancel(() -> stackPane.getChildren().removeAll(overlay, popup));
        }

        if (popup instanceof  NewRoutinePopupBox){
            ((NewRoutinePopupBox) popup).setOnSave(routine -> {switchRoutine(routine);
                routineMenuComboBox.getItems().add(routine); routineMenuComboBox.setValue(routine);
                stackPane.getChildren().removeAll(overlay, popup);});
        }

        if (popup instanceof RoutineEditPopupBox){
            ((RoutineEditPopupBox) popup).setOnSave(() -> {
                loadWeek();
                int idx = routineMenuComboBox.getItems().indexOf(routineService.getCurrentViewedRoutine());
                if (idx >= 0) {
                    routineMenuComboBox.getItems().set(idx, routineService.getCurrentViewedRoutine());
                }
                stackPane.getChildren().removeAll(overlay, popup);
            });
            ((RoutineEditPopupBox) popup).setOnDelete(routine -> {
                routineMenuComboBox.getItems().remove(routine);
            routineMenuComboBox.setValue(routineService.getCurrentViewedRoutine()); stackPane.getChildren().removeAll(overlay, popup);
            loadWeek();});
        }

        if (popup instanceof ElementPopupBox){
            popup.setMaxSize(400, 130);
            ((ElementPopupBox) popup).setOnEdit(() -> {loadWeek(); System.out.println("onEdit Run");});
        }
    }

    private void toggleRoutineMode(){
        calendarStackPane.setManaged(false);
        calendarStackPane.setVisible(false);
        routineHBox.setManaged(true);
        routineHBox.setVisible(true);
    }

    private void toggleCalendarMode(){
        calendarStackPane.setManaged(true);
        calendarStackPane.setVisible(true);
        routineHBox.setVisible(false);
        routineHBox.setManaged(false);
    }
}
