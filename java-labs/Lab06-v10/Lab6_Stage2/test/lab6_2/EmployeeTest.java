package lab6_2;

import java.io.Serializable;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import static org.junit.jupiter.api.Assertions.*;

class EmployeeTest {
    @Test
    @DisplayName("Employee абстрактный и поддерживает сериализацию")
    void abstractSerializableBase() {
        assertTrue(Modifier.isAbstract(Employee.class.getModifiers()));
        assertTrue(Serializable.class.isAssignableFrom(Employee.class));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void invalidIdSalaryOrTeamSize(int invalid) {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> new Manager(invalid, "Анна", 100, 1)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Manager(1, "Анна", invalid, 1)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Manager(1, "Анна", 100, invalid))
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingNameOrSpecialization(String text) {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> new Manager(1, text, 100, 4)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Analyst(1, "А", 100, text)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Programmer(1, "Б", 100, text)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Tester(1, "В", 100, text)),
            () -> assertThrows(IllegalArgumentException.class, () -> new Designer(1, "Г", 100, text))
        );
    }

    @Test
    @DisplayName("Неверная зарплата отклоняется без изменения работника")
    void failedSetterKeepsSalary() {
        Employee employee = new Programmer(1, "Иван", 4000, "Java");
        employee.setSalary(4200);
        assertThrows(IllegalArgumentException.class, () -> employee.setSalary(0));
        assertEquals(4200, employee.getSalary());
    }
}
