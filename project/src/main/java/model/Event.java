package model;

import util.TimeSpec;
import util.Weekday;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class Event implements TimeSpec {
    private int id;
    private String name;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;

    public Event(String name, LocalDate date, LocalTime startTime, LocalTime endTime) {
        this.name = name;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }


    public LocalTime startTime(){
        return startTime;
    }

    public LocalTime endTime(){
        return endTime;
    }

    public Weekday weekday(){
        return Weekday.from(date.getDayOfWeek());
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalDate getDate() {
        return date;
    }


    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public boolean isConflicting(Event other) {
        return other.date.equals(date) && other.endTime().toSecondOfDay() > this.startTime.toSecondOfDay() &&
                other.startTime.toSecondOfDay() < this.endTime.toSecondOfDay();
    }
}
