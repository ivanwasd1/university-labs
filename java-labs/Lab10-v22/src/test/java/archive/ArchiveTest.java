package archive;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static archive.IndexField.*;
import static org.junit.jupiter.api.Assertions.*;

class ArchiveTest {
    @TempDir Path temp;
    private EmployeeFile file;
    private final Employee a = worker("Иванов", 10, 2, "Инженер");
    private final Employee b = worker("Петров", 2, 1, "Аналитик");
    private final Employee c = worker("Орлов", 3, 2, "Инженер");

    private Employee worker(String name, int number, int department, String position) {
        return new Employee(name, number, department, position, BigDecimal.TEN, LocalDate.of(2020, 5, 1), null);
    }

    @BeforeEach void setUp() throws IOException {
        file = new EmployeeFile(temp.resolve("test.dat").toString());
        file.fill(List.of(a, b, c));
    }

    @AfterEach void close() throws IOException { file.close(); }

    @Test void fileOrder() throws IOException {
        assertEquals(List.of(a, b, c), file.all().stream().map(EmployeeFile.Row::employee).toList());
    }

    @Test void numericOrder() throws IOException {
        assertEquals(b, file.query(NUMBER, "↑", "").get(0).employee());
        assertEquals(a, file.query(NUMBER, "↓", "").get(0).employee());
    }

    @Test void sameDepartment() throws IOException {
        assertEquals(2, file.query(DEPARTMENT, "=", "2").size());
    }

    @Test void caseInsensitiveText() throws IOException {
        assertEquals(a, file.query(NAME, "=", "иванов").get(0).employee());
        assertEquals(2, file.query(POSITION, "=", "инженер").size());
    }

    @Test void strictBounds() throws IOException {
        assertEquals(1, file.query(NUMBER, ">", "3").size());
        assertEquals(1, file.query(NUMBER, "<", "3").size());
    }

    @Test void editAfterSorting() throws IOException {
        var row = file.query(NUMBER, "↑", "").get(0);
        Employee changed = worker("Петров", 2, 3, "Старший аналитик");
        file.save(row, changed);
        assertEquals(List.of(a, c, changed), file.all().stream().map(EmployeeFile.Row::employee).toList());
    }

    @Test void duplicateNumber() {
        assertThrows(IllegalArgumentException.class, () -> file.save(null, a));
    }

    @Test void logicalDelete() throws IOException {
        var offset = file.all().get(0).offset();
        file.delete(offset);
        assertThrows(IOException.class, () -> file.read(offset));
        assertEquals(1, file.query(DEPARTMENT, "=", "2").size());
    }

    @Test void invalidDates() {
        assertThrows(IllegalArgumentException.class, () -> new Employee("Иванов", 3, 1, "Инженер",
                BigDecimal.TEN, LocalDate.of(2024, 1, 1), LocalDate.of(2023, 1, 1)));
    }

    @Test void invalidFile() throws IOException {
        Path path = Files.writeString(temp.resolve("broken.dat"), "broken");
        try (var bad = new EmployeeFile(path.toString())) {
            assertThrows(IOException.class, bad::all);
        }
    }
}
