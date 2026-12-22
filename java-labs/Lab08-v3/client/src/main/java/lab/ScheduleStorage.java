package lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static lab.Json.MAPPER;

class ScheduleStorage {
    private final Path file;
    private List<Slot> slots;

    ScheduleStorage(String user) throws IOException {
        if (!user.matches("[a-zA-Zа-яА-ЯёЁ0-9_-]{1,32}"))
            throw new IllegalArgumentException("Имя: 1–32 буквы, цифры, дефис или подчёркивание");
        file = Path.of("schedules", "user-" + user + ".json");
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) {
            var stored = Arrays.asList(MAPPER.readValue(file.toFile(), Slot[].class));
            save(stored.stream().filter(s -> s.end().isAfter(LocalDateTime.now())).toList());
        } else {
            save(List.of());
        }
    }

    private void save(List<Slot> next) throws IOException {
        var temp = file.resolveSibling(file.getFileName() + ".tmp");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), next);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        slots = next;
    }

    List<Slot> slots() {
        return slots;
    }

    void add(int day, String from, String to) throws IOException {
        if (day < 0 || day > 7) throw new IllegalArgumentException("День от 0 до 7");
        var date = LocalDate.now().plusDays(day);
        Slot slot = new Slot(date.atTime(LocalTime.parse(from)), date.atTime(LocalTime.parse(to)));
        var now = LocalDateTime.now();
        if (!slot.end().isAfter(now) || slot.end().isAfter(now.plusDays(7)))
            throw new IllegalArgumentException("Выберите время в ближайшие 7 суток");
        var next = new ArrayList<>(slots);
        next.add(slot);
        save(Slot.merge(next));
    }

    void remove(int number) throws IOException {
        if (number < 1 || number > slots.size()) throw new IllegalArgumentException("Нет такого интервала");
        var next = new ArrayList<>(slots);
        next.remove(number - 1);
        save(next);
    }

    void show() {
        System.out.println("Локальная доступность до вычета встреч (" + file + "):");
        if (slots.isEmpty()) System.out.println("Пока пусто. Пример: add 1 10:00 12:00");
        for (int i = 0; i < slots.size(); i++) System.out.println((i + 1) + ") " + slots.get(i));
    }
}
