package model;

import dao.EventDAO;
import util.*;

import java.io.IOException;
import java.sql.Connection;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

import static util.REConflictResolvement.EVENT;

public class CalendarService {
    private final List<Event> events; // for task events and plain events
    private final RoutineService routineService;
    private final EventDAO eventDAO;
    private List<RoutineEventConflict> conflicts;

    public CalendarService(RoutineService routineService, Connection conn) {
        this.routineService = routineService;
        this.eventDAO = new EventDAO(conn);
        this.events = eventDAO.getAllEvents();
        this.conflicts = eventDAO.getAllConflicts();
    }

    public static boolean isSameWeek(LocalDate a, LocalDate b) {
        LocalDate mondayA = a.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate mondayB = b.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return mondayA.equals(mondayB);
    }



    public List<Event> getSameWeekEvents(LocalDate date) {
        Routine routine = routineService.getCurrentViewedRoutine();

        List<Event> result = new ArrayList<>();

        if (routine != null ){
            int weeknum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), date);
            for (ElementTimePair pair : routine.getWeek(weeknum)){

                RoutineEvent routineEvent = new RoutineEvent(pair.element().getName(), getDateForWeekday(date, pair.timeSpec().weekday()),
                        pair.timeSpec().startTime(), pair.timeSpec().endTime(), routine.getId(), pair.element().getId());
                System.out.println(routineEvent);
                if (validateReturnedRoutineEvent(routineEvent, routine)) {
                    result.add(routineEvent);
                }
            }
        }

        for (Event event : events) {
            if (isSameWeek(date, event.getDate())) {
                if (routine == null || validateReturnedEvent(event, result, routine)) {
                    result.add(event);
                }
            }
        }

        return result;
    }


    public ElementTimePairEventConflict checkRoutineEventConflits(Routine routine) {
        System.out.println("checking conflicts");
        for (Event event : events) {
            RoutineEventConflict eventConflict = getEventConflict(event, routine);
            boolean conflictStillExists = false;
            List<ElementTimePair> elementTimePairList = new ArrayList<>();
            if (!event.getDate().isBefore(routine.getStartDate())){
                int weekNum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), event.getDate());
                Weekday weekday = Weekday.from(event.getDate().getDayOfWeek());

                RoutineTimeSpec eventTempSpec = new RoutineTimeSpec(event.startTime(), event.endTime(), weekday, weekNum);
                System.out.println("eventTempSpec: " + eventTempSpec);
                for (ElementTimePair pair : routine.getAllPairs()) {

                    if (pair.timeSpec().isConflicting(eventTempSpec)) {
                        conflictStillExists = true;
                        elementTimePairList.add(pair);
                    }
                }
            }
            if (eventConflict != null && !conflictStillExists) {
                removeConflict(eventConflict);
            }
            if (conflictStillExists && eventConflict == null) {
                System.out.println("Returning conflict");
                return new ElementTimePairEventConflict(elementTimePairList, event, routine);
            }
            }
        return null;
    }

    public void addConflict(RoutineEventConflict conflict) {
        conflicts.add(conflict);
        eventDAO.addConflict(conflict);
    }

    public void removeConflict(RoutineEventConflict conflict){
        conflicts.remove(conflict);
        eventDAO.deleteConflict(conflict);
    }

    public void changeConflictResolvement(RoutineEventConflict conflict, REConflictResolvement resolvement) {
        if (!conflicts.contains(conflict)) {
            throw new IllegalArgumentException("No such conflict in service");
        }

        REConflictResolvement oldResolvement = conflict.getResolvement();
        if (oldResolvement == resolvement) {
            return;
        }

        conflict.setResolvement(resolvement);
        try {
            eventDAO.updateResolvement(conflict);
        } catch (RuntimeException e) {
            conflict.setResolvement(oldResolvement);
            throw e;
        }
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

    public Event getEventById(int id){
        for (Event event : events){
            if (event.getId() == id){
                return event;
            }
        }

        return null;
    }

    public void addEvent(Event newEvent) throws ConflictingTimeSpecsException, IOException {
        if (newEvent.getName() == null || newEvent.getDate() == null || newEvent.getStartTime() == null
        || newEvent.getEndTime() == null) {
            throw new IOException("Please specify all fields");
        }

        if (newEvent.getName().length() > 40) {
            throw new IOException("Event name cannot be longer than 40");
        }

        if (!newEvent.getStartTime().isBefore(newEvent.getEndTime())) {
            throw new IOException("Event must start before it ends");
        }
        for (Event event : events){
            if (event.isConflicting(newEvent)){
                throw new ConflictingTimeSpecsException("This event conflicts with " + event.getName());
            }
        }
        eventDAO.addEvent(newEvent);
        events.add(newEvent);
    }

    public void updateEvent(Event event, String newName, LocalTime newStartTime, LocalTime newEndTime,
                            LocalDate newDate) throws IOException, ConflictingTimeSpecsException {
        if (!events.contains(event)) {
            throw new IllegalArgumentException();
        }

        if (newName.length() > 40) {
            throw new IOException("Event name cannot be longer than 40");
        }

        if (!newStartTime.isBefore(newEndTime)) {
            throw new IOException("Event must start before it ends");
        }

        Event tempEvent = new Event("temp", newDate, newStartTime, newEndTime);
        for (Event e : events) {
            if (e.isConflicting(tempEvent) && e != event) {
                throw new ConflictingTimeSpecsException("This event conflicts with " + e.getName());
            }
        }

        event.setDate(newDate);
        event.setStartTime(newStartTime);
        event.setEndTime(newEndTime);
        event.setName(newName);
        eventDAO.updateEvent(event);
    }



    private boolean validateReturnedRoutineEvent(RoutineEvent event, Routine routine) {
            if (event.getDate().isBefore(routine.getStartDate())) {
                return false;
            }
            for (Event e : events) {
                if (event.isConflicting(e) && getEventConflict(e, routine).getResolvement() == EVENT) {
                    return false;
                }
            }

            return true;

    }

    private boolean validateReturnedEvent(Event event, List<Event> currentlyAddedEvents, Routine routine) {
        boolean isPrefferedInConflict = (getEventConflict(event, routine) == null) || getEventConflict(event, routine).getResolvement() == EVENT;
        for (Event e : currentlyAddedEvents) {
            if (e instanceof RoutineEvent re && e.isConflicting(event) && !isPrefferedInConflict) {
                return false;
            }
        }

        return true;
    }


    public void reload() {
        events.clear();
        events.addAll(eventDAO.getAllEvents());
        conflicts = eventDAO.getAllConflicts();
    }

    public void deleteEvent(Event event) {
        if (!events.contains(event)){
            throw new IllegalArgumentException("No such event in service");
        }
        eventDAO.deleteEvent(event);
        events.remove(event);
        conflicts = eventDAO.getAllConflicts();
    }

    public void changeEventTimeSpec(Event event, LocalTime startTime, LocalTime endTime, LocalDate date)
            throws IOException, ConflictingTimeSpecsException {
        if (!startTime.isBefore(endTime)) {
            throw new IOException("Event must start before it ends");
        }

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

    public Routine getCurrentRoutine() {
        return routineService.getCurrentViewedRoutine();
    }
}
