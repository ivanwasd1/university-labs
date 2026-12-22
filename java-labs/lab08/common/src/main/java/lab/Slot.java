package lab;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record Slot(LocalDateTime start, LocalDateTime end) {
    public Slot {
        if (start == null || end == null || !start.isBefore(end)
                || start.getSecond() != 0 || end.getSecond() != 0
                || start.getNano() != 0 || end.getNano() != 0) {
            throw new IllegalArgumentException("Нужен интервал с точностью до минуты, начало раньше конца");
        }
    }

    // Границы [start, end) позволяют назначить следующую встречу ровно в end.
    public boolean overlaps(Slot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public boolean contains(Slot other) {
        return !start.isAfter(other.start) && !end.isBefore(other.end);
    }

    public static List<Slot> merge(List<Slot> slots) {
        var result = new ArrayList<Slot>();
        for (Slot next : slots.stream().sorted(Comparator.comparing(Slot::start)).toList()) {
            if (result.isEmpty() || result.getLast().end.isBefore(next.start)) {
                result.add(next);
            } else if (result.getLast().end.isBefore(next.end)) {
                result.add(new Slot(result.removeLast().start, next.end));
            }
        }
        return result;
    }

    @Override public String toString() {
        return start + " — " + end;
    }
}
