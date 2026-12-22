package lab6_2;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.NoSuchElementException;
import static org.junit.jupiter.api.Assertions.*;

class EmployeeFileConnectorTest {
    @TempDir Path directory;

    private EmployeeFileConnector connector() {
        return new EmployeeFileConnector(directory.resolve("employees.dat"));
    }

    static Employee[] workers() {
        return new Employee[] {
            new Manager(11, "Анна", 4500, 6),
            new Analyst(21, "Иван", 3400, "BI"),
            new Programmer(31, "Максим", 4000, "Java"),
            new Tester(41, "Юлия", 2900, "API"),
            new Designer(51, "Ольга", 3200, "Figma")
        };
    }

    @Test
    @DisplayName("Все пять профессий сохраняются вместе со своими полями")
    void roundTrip() throws Exception {
        Employee[] original = workers();
        connector().save(original);
        original[2].setSalary(9999);
        Employee[] copy = connector().read();
        assertEquals(5, copy.length);
        String[] names = {"Анна", "Иван", "Максим", "Юлия", "Ольга"};
        String[] details = {"6", "BI", "Java", "API", "Figma"};
        for (int i = 0; i < copy.length; i++) {
            assertNotSame(original[i], copy[i]);
            assertEquals(original[i].getClass(), copy[i].getClass());
            assertEquals(original[i].getId(), copy[i].getId());
            String line = copy[i].describe(LocalizationTest.messages("ru-RU"));
            assertTrue(line.contains(names[i]), line);
            assertTrue(line.contains(details[i]), line);
        }
        assertEquals(4000, copy[2].getSalary());
    }

    @Test
    @DisplayName("Поиск по ID и изменение сохраняются после повторного открытия")
    void updateOneEmployee() throws Exception {
        connector().save(workers());
        Employee employee = connector().findById(31);
        assertInstanceOf(Programmer.class, employee);
        employee.setSalary(4200);
        connector().update(employee);
        assertEquals(4200, connector().findById(31).getSalary());
        assertEquals(3400, connector().findById(21).getSalary());
        assertEquals(5, connector().read().length);
    }

    @Test
    @DisplayName("Неизвестный ID при поиске и обновлении не портит файл")
    void missingRecord() throws Exception {
        connector().save(workers());
        Path file = directory.resolve("employees.dat");
        byte[] before = Files.readAllBytes(file);
        assertThrows(NoSuchElementException.class, () -> connector().findById(99));
        assertThrows(NoSuchElementException.class, () -> connector().update(new Manager(99, "А", 1, 1)));
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    @Test
    @DisplayName("Пустой массив заменяет предыдущие данные")
    void emptyArray() throws Exception {
        connector().save(workers());
        connector().save(new Employee[0]);
        assertEquals(0, connector().read().length);
        assertThrows(NoSuchElementException.class, () -> connector().findById(11));
    }

    @Test
    @DisplayName("Файл отсутствует")
    void noFile() {
        assertThrows(NoSuchFileException.class, () -> connector().read());
    }

    @Test
    @DisplayName("Повреждённый поток сериализации")
    void brokenStream() throws Exception {
        Files.writeString(directory.resolve("employees.dat"), "broken");
        assertThrows(StreamCorruptedException.class, () -> connector().read());
    }

    @Test
    @DisplayName("В файле сериализован объект другого типа")
    void wrongType() throws Exception {
        try (var out = new ObjectOutputStream(Files.newOutputStream(directory.resolve("employees.dat")))) {
            out.writeObject("Это строка");
        }
        assertThrows(InvalidObjectException.class, () -> connector().read());
    }
}
