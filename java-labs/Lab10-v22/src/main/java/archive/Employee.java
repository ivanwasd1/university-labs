package archive;

import java.io.Serializable;
import java.time.LocalDate;
import java.math.BigDecimal;

public record Employee(
        String fullName,
        int personnelNumber,
        int departmentNumber,
        String position,
        BigDecimal salary,
        LocalDate hireDate,
        LocalDate dismissalDate
) implements Serializable {

    private static final long serialVersionUID = 1L;

    public Employee {
        if (fullName == null || fullName.isBlank())
            throw new IllegalArgumentException("Некорректное ФИО");

        if (personnelNumber <= 0)
            throw new IllegalArgumentException("Некорректный табельный номер");

        if (departmentNumber <= 0)
            throw new IllegalArgumentException("Некорректный номер отдела");

        if (position == null || position.isBlank())
            throw new IllegalArgumentException("Некорректная должность");

        if (salary == null || salary.signum() <= 0)
            throw new IllegalArgumentException("Некорректный оклад");

        if (hireDate == null)
            throw new IllegalArgumentException("Не указана дата поступления");

        if (dismissalDate != null && dismissalDate.isBefore(hireDate))
            throw new IllegalArgumentException("Некорректная дата увольнения");

        fullName = fullName.trim();
        position = position.trim();
    }

    @Override
    public String toString() {
        return String.format(
                "%s | Таб. номер: %d | Отдел: %d | %s | Оклад: %s | " +
                        "Принят: %s | Уволен: %s",
                fullName, personnelNumber, departmentNumber,
                position, salary, hireDate,
                dismissalDate == null ? "Нет" : dismissalDate
        );
    }
}
