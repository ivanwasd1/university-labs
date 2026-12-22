package archive;

import java.util.Comparator;

public enum IndexField {
    NAME("ФИО"), NUMBER("Табельный №"), DEPARTMENT("Отдел"), POSITION("Должность");

    private final String label;

    IndexField(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }

    public String getKey(Employee employee) {
        return switch (this) {
            case NAME -> employee.fullName();
            case NUMBER -> String.valueOf(employee.personnelNumber());
            case DEPARTMENT -> String.valueOf(employee.departmentNumber());
            case POSITION -> employee.position();
        };
    }

    public Comparator<String> comparator() {
        return switch (this) {
            case NUMBER, DEPARTMENT ->
                    Comparator.comparingInt(Integer::parseInt);

            case NAME, POSITION ->
                    String.CASE_INSENSITIVE_ORDER;
        };
    }

    public String parseKey(String value) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException("Пустое значение индекса");

        value = value.trim();

        if (this == NUMBER || this == DEPARTMENT) {
            int number = Integer.parseInt(value);

            if (number <= 0)
                throw new IllegalArgumentException("Номер должен быть больше 0");

            return String.valueOf(number);
        }

        return value;
    }
}
