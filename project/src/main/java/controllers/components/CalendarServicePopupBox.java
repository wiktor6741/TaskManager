package controllers.components;

import model.CalendarService;

public abstract class CalendarServicePopupBox extends PopupBox {
    protected final CalendarService calendarService;

    public CalendarServicePopupBox(CalendarService calendarService) {
        this.calendarService = calendarService;
    }
}
