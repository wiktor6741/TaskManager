package model;

import dao.EventDAO;

import java.util.ArrayList;
import java.util.List;

public class CalendarService {
    private final List<Event> events; // for task events and plain events
    private final RoutineService routineService;
    private final EventDAO eventDAO;

    public CalendarService(RoutineService routineService, EventDAO eventDAO) {
        this.routineService = routineService;
        this.eventDAO = eventDAO;
        this.events = eventDAO.getAllEvents();
    }


}
