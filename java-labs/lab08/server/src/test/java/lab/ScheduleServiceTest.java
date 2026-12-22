package lab;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleServiceTest {
    private final ScheduleService scheduler = new ScheduleService();
    private final LocalDateTime now = LocalDateTime.of(2026, 9, 1, 8, 0);

    private Slot slot(int start, int end) {
        return new Slot(now.plusHours(start), now.plusHours(end));
    }

    @Test void clipsWeekMergesWindowsAndSubtractsBookings() {
        var free = scheduler.free(List.of(slot(2, 6), slot(-2, 2), slot(165, 180)),
                List.of(slot(1, 3), slot(2, 4), slot(6, 7)), now);
        assertEquals(List.of(slot(0, 1), slot(4, 6), slot(165, 168)), free);
    }

    @Test void skipsShortGapsAndAcceptsExactFit() {
        var a = List.of(slot(0, 3), slot(4, 8));
        var b = List.of(slot(2, 6));
        assertEquals(slot(4, 6), scheduler.firstMatch(a, b, 120).orElseThrow());
        assertTrue(scheduler.firstMatch(a, b, 121).isEmpty());
    }
}
