package lab;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static lab.Meeting.Status.*;

@Service
@RequiredArgsConstructor
class MeetingService {
    private final People people;
    private final Meetings meetings;
    private final ScheduleService scheduler;
    private final Clock clock;

    record Delivery(String user, Event event) {}

    @Transactional
    public List<Delivery> process(String user, Request request) {
        var out = new ArrayList<Delivery>();
        // Первая целая минута строго в будущем.
        var now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);
        for (Meeting m : meetings.findByStatus(PENDING)) {
            if (m.getStartsAt().isBefore(now)) {
                m.close(EXPIRED);
                both(out, m);
            }
        }
        switch (request.type()) {
            case LOGIN, SYNC -> {
                List<Slot> slots = request.slots();
                if (slots == null || slots.stream().anyMatch(java.util.Objects::isNull)) {
                    throw new IllegalArgumentException("Передайте список интервалов");
                }
                Person person = people.findById(user).orElseGet(() -> new Person(user));
                // Храним только доступность в пределах ближайших семи суток.
                person.replace(scheduler.free(slots, List.of(), now));
                people.save(person);
                boolean login = request.type() == Request.Command.LOGIN;
                out.add(new Delivery(user, new Event(login ? "WELCOME" : "SYNCED", 0, null,
                        user + ", расписание принято. Интервалов: " + person.getWindows().size())));
                for (Meeting m : meetings.findByStatus(PENDING)) {
                    if (!m.includes(user)) continue;
                    if (person.schedule().stream().noneMatch(s -> s.contains(m.slot()))) {
                        m.close(CANCELLED);
                        both(out, m);
                    } else if (login) {
                        out.add(new Delivery(user, m.event()));
                    }
                }
            }
            case USERS -> {
                var names = people.findAll().stream().map(Person::getName).sorted().toList();
                out.add(new Delivery(user, Event.info("Зарегистрированы: " + String.join(", ", names))));
            }
            case LIST -> {
                var list = meetings.findBySenderOrRecipientOrderById(user, user);
                if (list.isEmpty()) out.add(new Delivery(user, Event.info("Встреч пока нет")));
                for (Meeting m : list) out.add(new Delivery(user, m.event()));
            }
            case REQUEST_MEETING -> {
                String other = request.user();
                int duration = request.minutes();
                if (other == null || !people.existsById(other))
                    throw new IllegalArgumentException("Пользователь не зарегистрирован");
                if (other.equals(user)) throw new IllegalArgumentException("Выберите другого участника");
                if (duration < 1 || duration > 10080)
                    throw new IllegalArgumentException("Укажите длительность от 1 до 10080 минут");
                var slot = scheduler.firstMatch(free(user, now), free(other, now), duration)
                        .orElseThrow(() -> new IllegalArgumentException("Нет общего свободного времени"));
                both(out, meetings.save(new Meeting(user, other, slot)));
            }
            case CONFIRM, DECLINE -> {
                Meeting m = meetings.findById(request.id()).filter(item -> item.includes(user))
                        .orElseThrow(() -> new IllegalArgumentException("Предложение не найдено"));
                if (m.getStatus() != PENDING) {
                    out.add(new Delivery(user, Event.error("Предложение закрыто: " + m.getStatus())));
                } else if (request.type() == Request.Command.DECLINE) {
                    m.close(DECLINED);
                    both(out, m);
                } else {
                    if (!available(m.getSender(), m.slot(), now) || !available(m.getRecipient(), m.slot(), now)) {
                        m.close(CANCELLED);
                    } else {
                        m.confirm(user);
                    }
                    both(out, m);
                    if (m.getStatus() == CONFIRMED) cancelConflicts(m, out);
                }
            }
        }
        return out;
    }

    private List<Slot> free(String user, LocalDateTime now) {
        var busy = meetings.findByStatus(CONFIRMED).stream()
                .filter(m -> m.includes(user)).map(Meeting::slot).toList();
        return scheduler.free(people.findById(user).orElseThrow().schedule(), busy, now);
    }

    private boolean available(String user, Slot slot, LocalDateTime now) {
        return free(user, now).stream().anyMatch(s -> s.contains(slot));
    }

    private void cancelConflicts(Meeting booked, List<Delivery> out) {
        for (Meeting m : meetings.findByStatus(PENDING)) {
            if ((m.includes(booked.getSender()) || m.includes(booked.getRecipient()))
                    && m.slot().overlaps(booked.slot())) {
                m.close(CANCELLED);
                both(out, m);
            }
        }
    }

    private void both(List<Delivery> out, Meeting m) {
        Event event = m.event();
        out.add(new Delivery(m.getSender(), event));
        out.add(new Delivery(m.getRecipient(), event));
    }
}
