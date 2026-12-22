package lab;

import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
class ScheduleService {
    // Пересекаем доступность с горизонтом недели и вычитаем уже занятое время.
    List<Slot> free(List<Slot> schedule, List<Slot> busy, LocalDateTime now) {
        var result = new ArrayList<Slot>();
        var reservations = Slot.merge(busy);
        for (Slot window : Slot.merge(schedule)) {
            var start = later(now, window.start());
            var end = earlier(now.plusDays(7), window.end());
            for (Slot taken : reservations) {
                if (!start.isBefore(end) || !taken.start().isBefore(end)) break;
                if (!taken.end().isAfter(start)) continue;
                if (start.isBefore(taken.start())) result.add(new Slot(start, taken.start()));
                start = taken.end();
            }
            if (start.isBefore(end)) result.add(new Slot(start, end));
        }
        return result;
    }

    Optional<Slot> firstMatch(List<Slot> a, List<Slot> b, int minutes) {
        for (Slot left : a) {
            for (Slot right : b) {
                var start = later(left.start(), right.start());
                var end = earlier(left.end(), right.end());
                if (!start.plusMinutes(minutes).isAfter(end)) {
                    return Optional.of(new Slot(start, start.plusMinutes(minutes)));
                }
            }
        }
        return Optional.empty();
    }

    private LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private LocalDateTime earlier(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
