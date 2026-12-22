package lab6_2;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class LocalizationTest {
    @TempDir Path temp;

    static ResourceBundle messages(String tag) {
        Locale locale = Locale.forLanguageTag(tag);
        for (String base : List.of("lab6.messages", "lab6_2.messages", "messages")) {
            try {
                ResourceBundle bundle = ResourceBundle.getBundle(base, locale);
                if (locale.equals(bundle.getLocale())) return bundle;
            } catch (MissingResourceException ignored) {
                // Проверяем следующий путь в локальной версии проекта.
            }
        }
        throw new AssertionError("Нет ресурсов для " + tag);
    }

    // В исходном Employee нет геттера даты. Читаем поле только в тесте.
    private static Date creationDate(Employee employee) throws Exception {
        Field field = Employee.class.getDeclaredField("createdAt");
        field.setAccessible(true);
        assertEquals(Date.class, field.getType());
        return (Date) field.get(employee);
    }

    @Test
    void allFiveCreationDatesSurviveSerialization() throws Exception {
        long before = System.currentTimeMillis();
        Employee[] workers = EmployeeFileConnectorTest.workers();
        long after = System.currentTimeMillis();
        for (int i = 0; i < workers.length; i++) {
            Date date = creationDate(workers[i]);
            assertTrue(before <= date.getTime() && date.getTime() <= after);
            // Фиксированная дата выявит подмену текущим временем при чтении.
            date.setTime(1_600_000_000_000L + i * 1000L);
        }
        var file = new EmployeeFileConnector(temp.resolve("dates.dat"));
        file.save(workers);
        Employee[] restored = file.read();
        assertEquals(workers.length, restored.length);
        for (int i = 0; i < workers.length; i++) {
            assertEquals(creationDate(workers[i]), creationDate(restored[i]));
        }
    }

    @ParameterizedTest
    @CsvSource({"ru-RU,Программист,зарплата,дата создания",
                "be-BY,Праграміст,заробак,дата стварэння",
                "en-GB,Programmer,salary,created"})
    void localizedRolesNumbersAndDates(String tag, String role, String salary, String date) throws Exception {
        ResourceBundle bundle = messages(tag);
        Locale locale = Locale.forLanguageTag(tag);
        var format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, locale);
        for (Employee worker : EmployeeFileConnectorTest.workers()) {
            Date created = creationDate(worker);
            created.setTime(1_600_000_000_000L);
            String line = worker.describe(bundle);
            assertTrue(line.contains(salary), line);
            assertTrue(line.contains(date), line);
            assertTrue(line.contains(NumberFormat.getIntegerInstance(locale).format(worker.getSalary())), line);
            assertTrue(line.contains(format.format(created)), line);
            if (worker instanceof Programmer) assertTrue(line.contains(role), line);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"be-BY", "en-GB"})
    void sameKeysAsRussian(String tag) {
        ResourceBundle bundle = messages(tag);
        assertEquals(messages("ru-RU").keySet(), bundle.keySet());
        for (String key : bundle.keySet()) assertFalse(bundle.getString(key).isBlank(), key);
    }
}
