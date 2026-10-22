package util;

import model.Event;
import model.Routine;

import java.util.List;

public record ElementTimePairEventConflict(List<ElementTimePair> pairs, Event event, Routine routine) {

}
