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

public class CalendarService {
    private final List<Event> events; // for task events and plain events
    private final RoutineService routineService;
    private final EventDAO eventDAO;

    public CalendarService(RoutineService routineService, EventDAO eventDAO) {
        this.routineService = routineService;
        this.eventDAO = eventDAO;
        this.events = eventDAO.getAllEvents();
    }

    private boolean isSameWeek(LocalDate a, LocalDate b) {
        LocalDate mondayA = a.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate mondayB = b.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return mondayA.equals(mondayB);
    }



    public List<Event> getSameWeekEvents(LocalDate date) {
        List<Event> result = new ArrayList<>();
        for (Event event : events) {
            if (isSameWeek(date, event.getDate())) {
                result.add(event);
            }
        }

        if (routineService.getCurrentViewedRoutine() != null ){
            Routine routine = routineService.getCurrentViewedRoutine();
            int weeknum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), date);
            for (ElementTimePair pair : routine.getWeek(weeknum)){
                result.add(new RoutineEvent(pair.element().getName(), getDateForWeekday(date, pair.timeSpec().weekday()),
                        pair.timeSpec().startTime(), pair.timeSpec().endTime(), routine.getId(), pair.element().getId()));
            }
        }

        return result;
    }


    public List<ElementTimePairEventConflict> routineEventConflits(Routine routine) {
        List<ElementTimePairEventConflict> conflicts = new ArrayList<>();
        for (Event event : events) {
            if (!event.getDate().isBefore(routine.getStartDate())){
                int weekNum = calculateWeekNum(routine.getWeekCount(), routine.getStartDate(), event.getDate());
                Weekday weekday = Weekday.from(event.getDate().getDayOfWeek());

                RoutineTimeSpec eventTempSpec = new RoutineTimeSpec(event.startTime(), event.endTime(), weekday, weekNum);

                for (ElementTimePair pair : routine.getAllPairs()) {
                    if (pair.timeSpec().isConflicting(eventTempSpec)) {
                        conflicts.add(new ElementTimePairEventConflict(pair, event));
                    }
                }
                }
            }

        return conflicts;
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

    public void deleteEvent(Event event) {
        if (!events.contains(event)){
            throw new IllegalArgumentException("No such event in service");
        }
        eventDAO.deleteEvent(event);
        events.remove(event);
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
