package lab;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor
class Person {
    @Id
    private String name;

    @ElementCollection
    private List<Window> windows = new ArrayList<>();

    Person(String name) {
        this.name = name;
    }

    void replace(List<Slot> slots) {
        windows.clear();
        for (Slot slot : slots) windows.add(new Window(slot));
    }

    List<Slot> schedule() {
        return windows.stream().map(w -> new Slot(w.startsAt, w.endsAt)).toList();
    }

    @Embeddable
    @NoArgsConstructor
    static class Window {
        LocalDateTime startsAt;
        LocalDateTime endsAt;

        Window(Slot slot) {
            startsAt = slot.start();
            endsAt = slot.end();
        }
    }
}
