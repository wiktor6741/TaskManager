package model;

import dao.EventDAO;
import util.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static util.REConflictResolvement.EVENT;
import static util.REConflictResolvement.ROUTINE;

public class CalendarService {
    private final List<Event> events; // for task events and plain events
    private final RoutineService routineService;
    private final EventDAO eventDAO;
    private List<RoutineEventConflict> conflicts;

    public CalendarService(RoutineService routineService, EventDAO eventDAO) {
        this.routineService = routineService;
        this.eventDAO = eventDAO;
        this.events = eventDAO.getAllEvents();
        this.conflicts = eventDAO.getAllConflicts();
    }

    private boolean isSameWeek(LocalDate a, LocalDate b) {
        LocalDate mondayA = a.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate mondayB = b.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return mondayA.equals(mondayB);
    }



    public List<Event> getSameWeekEvents(LocalDate date) {
        Routine routine = routineService.getCurrentViewedRoutine();

        List<Event> result = new ArrayList<>();
        for (Event event : events) {
            if (isSameWeek(date, event.getDate())) {
                if (routine == null || validateReturnedEvent(event, routine)) {
                    result.add(event);
                }
            }
        }

        if (routine != null ){
            int weeknum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), date);
            for (ElementTimePair pair : routine.getWeek(weeknum)){

                RoutineEvent routineEvent = new RoutineEvent(pair.element().getName(), getDateForWeekday(date, pair.timeSpec().weekday()),
                        pair.timeSpec().startTime(), pair.timeSpec().endTime(), routine.getId(), pair.element().getId());

                if (validateReturnedEvent(routineEvent, routine)) {
                    result.add(routineEvent);
                }
            }
        }

        return result;
    }


    public List<ElementTimePairEventConflict> checkRoutineEventConflits(Routine routine) {
        List<ElementTimePairEventConflict> eTPConflicts = new ArrayList<>();
        for (Event event : events) {
            RoutineEventConflict eventConflict = getEventConflict(event, routine);
            boolean conflictStillExists = false;
            if (!event.getDate().isBefore(routine.getStartDate())){
                int weekNum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), event.getDate());
                Weekday weekday = Weekday.from(event.getDate().getDayOfWeek());

                RoutineTimeSpec eventTempSpec = new RoutineTimeSpec(event.startTime(), event.endTime(), weekday, weekNum);


                for (ElementTimePair pair : routine.getAllPairs()) {

                    if (pair.timeSpec().isConflicting(eventTempSpec)) {
                        conflictStillExists = true;
                        if (eventConflict != null){
                            eTPConflicts.add(new ElementTimePairEventConflict(pair, event));
                        }
                    }
                }
                }
            if (eventConflict != null && !conflictStillExists) {
                removeConflict(eventConflict);
            }
            }

        return eTPConflicts;
    }

    public void addConflict(RoutineEventConflict conflict) {
        conflicts.add(conflict);
        eventDAO.addConflict(conflict);
    }

    public void removeConflict(RoutineEventConflict conflict){
        conflicts.remove(conflict);
        eventDAO.deleteConflict(conflict);
    }

    public List<RoutineEventConflict> getRoutineConflicts(Routine routine){
        List<RoutineEventConflict> result = new ArrayList<>();
        for (RoutineEventConflict c : conflicts){
            if (c.getRoutineId() == routine.getId()) {
                result.add(c);
            }
        }

        return result;
    }

    public RoutineEventConflict getEventConflict(Event event, Routine routine){
        for (RoutineEventConflict c : getRoutineConflicts(routine)){
            if (c.getEventId() == event.getId()){
                return c;
            }
        }

        return null;
    }

    public void addEvent(Event newEvent) throws ConflictingTimeSpecsException {
        for (Event event : events){
            if (event.isConflicting(newEvent)){
                throw new ConflictingTimeSpecsException("This event conflicts with " + event.getName());
            }
        }
        eventDAO.addEvent(newEvent);
        events.add(newEvent);
    }

    private boolean validateReturnedEvent(Event event, Routine routine) {
        if (event instanceof RoutineEvent routineEvent) {
            for (Event e : events) {
                if (routineEvent.isConflicting(e) && getEventConflict(e, routine).getResolvement() == EVENT) {
                    return false;
                }
            }

            return true;
        }

        RoutineEventConflict conflict = getEventConflict(event, routine);
        return conflict == null || conflict.getResolvement() != ROUTINE;
    }


    public void deleteEvent(Event event) {
        if (!events.contains(event)){
            throw new IllegalArgumentException("No such event in service");
        }
        eventDAO.deleteEvent(event);
        events.remove(event);
        conflicts = eventDAO.getAllConflicts();
    }

    public void changeEventTimeSpec(Event event, LocalTime startTime, LocalTime endTime, LocalDate date) throws ConflictingTimeSpecsException {
        Event tempEvent = new Event("temp", date, startTime, endTime);
        for (Event e : events){
            if (!(e == event) && e.isConflicting(tempEvent)){
                throw new ConflictingTimeSpecsException("This event conflicts with " + e.getName());
            }
        }

        event.setDate(date);
        event.setStartTime(startTime);
        event.setEndTime(endTime);
        eventDAO.updateEvent(event);
    }

    private int calculateWeekNum(int weekCount, LocalDate startDate, LocalDate targetDate){
        LocalDate startMonday = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate targetMonday = targetDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        long weeksSinceStart = ChronoUnit.WEEKS.between(startMonday, targetMonday);
        return (int) (weeksSinceStart % weekCount) + 1;
    }

    private LocalDate getDateForWeekday(LocalDate referenceDate, Weekday weekday) {
        return referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .plusDays(weekday.ordinal());
    }
}
