package util;

import java.time.DayOfWeek;

public enum Weekday {
    MON,
    TUE,
    WED,
    THU,
    FRI,
    SAT,
    SUN;

    public static Weekday parse(String string){
        return switch(string){
            case "MON" -> MON;
            case "TUE" -> TUE;
            case "WED" -> WED;
            case "THU" -> THU;
            case "FRI" -> FRI;
            case "SAT" -> SAT;
            case "SUN" -> SUN;
            default -> throw new IllegalArgumentException("Not a walid weekday");
        };
    }

    @Override
    public String toString(){
        return switch(this){
            case MON -> "MON";
            case TUE -> "TUE";
            case WED -> "WED";
            case THU -> "THU";
            case FRI -> "FRI";
            case SAT -> "SAT";
            case SUN -> "SUN";
        };
    }

    public int toInt(){
        return switch(this){
            case MON -> 0;
            case TUE -> 1;
            case WED -> 2;
            case THU -> 3;
            case FRI -> 4;
            case SAT -> 5;
            case SUN -> 6;
        };
    }

    public static Weekday from(DayOfWeek dayOfWeek) {
        return Weekday.valueOf(dayOfWeek.name().substring(0, 3));
    }

    public DayOfWeek toDayOfWeek() {
        return switch (this) {
            case MON -> DayOfWeek.MONDAY;
            case TUE -> DayOfWeek.TUESDAY;
            case WED -> DayOfWeek.WEDNESDAY;
            case THU -> DayOfWeek.THURSDAY;
            case FRI -> DayOfWeek.FRIDAY;
            case SAT -> DayOfWeek.SATURDAY;
            case SUN -> DayOfWeek.SUNDAY;
        };
    }
}
