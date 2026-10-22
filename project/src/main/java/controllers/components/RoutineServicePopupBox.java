package controllers.components;

import model.RoutineService;

public class RoutineServicePopupBox extends PopupBox{
    protected final RoutineService routineService;

    public RoutineServicePopupBox(RoutineService routineService){
        this.routineService = routineService;
    }
}
