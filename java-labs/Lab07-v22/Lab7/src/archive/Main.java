package archive;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public class Main {

    private static final String FILE_NAME = "employees.dat";

    public static void main(String[] args) {

        try (EmployeeFile file = new EmployeeFile(FILE_NAME)) {

            if (args.length > 0) {
                execute(file, args);
                return;
            }

            Scanner scanner = new Scanner(System.in);

            printHelp();

            while (true) {

                System.out.print("\n> ");

                if (!scanner.hasNextLine())
                    break;

                String line = scanner.nextLine().trim();

                if (line.equalsIgnoreCase("exit"))
                    break;

                if (line.isEmpty())
                    continue;

                String[] command = line.split("\\s+", 3);

                try {
                    execute(file, command);

                } catch (IllegalArgumentException | IOException e) {
                    System.out.println("Ошибка: " + e.getMessage());
                }
            }

        } catch (IllegalArgumentException | IOException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private static void execute(EmployeeFile file, String[] args)
            throws IOException {

        String command = args[0].toLowerCase(Locale.ROOT);

        switch (command) {

            case "fill" -> {
                checkArgs(args, 1);
                file.fill(testData());
                System.out.println("Файл заполнен");
            }

            case "list" -> {
                checkArgs(args, 1);
                file.printAll();
            }

            case "index" -> {
                checkArgs(args, 2);

                IndexField field = getField(args[1]);

                file.index(field).forEach((key, offsets) ->
                        System.out.println(key + " -> " + offsets));
            }

            case "asc" -> {
                checkArgs(args, 2);
                file.printSorted(getField(args[1]), true);
            }

            case "desc" -> {
                checkArgs(args, 2);
                file.printSorted(getField(args[1]), false);
            }

            case "find" -> {
                checkArgs(args, 3);
                file.find(getField(args[1]), args[2]);
            }

            case "greater" -> {
                checkArgs(args, 3);
                file.findGreater(getField(args[1]), args[2]);
            }

            case "less" -> {
                checkArgs(args, 3);
                file.findLess(getField(args[1]), args[2]);
            }

            case "delete" -> {
                checkArgs(args, 3);

                int count = file.delete(
                        getField(args[1]), args[2]
                );

                System.out.println("Удалено записей: " + count);
            }

            case "help" -> printHelp();

            default -> throw new IllegalArgumentException(
                    "Неизвестная команда"
            );
        }
    }

    private static IndexField getField(String value) {

        try {
            return IndexField.valueOf(
                    value.toUpperCase(Locale.ROOT)
            );

        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Допустимые поля: name, number, department, position"
            );
        }
    }

    private static void checkArgs(String[] args, int count) {

        if (args.length != count)
            throw new IllegalArgumentException(
                    "Неверное количество аргументов"
            );
    }

    private static List<Employee> testData() {

        return List.of(

                new Employee(
                        "Иванов Иван Иванович",
                        103, 2, "Инженер",
                        BigDecimal.valueOf(2500),
                        LocalDate.of(2020, 3, 10),
                        LocalDate.of(2025, 6, 12)
                ),

                new Employee(
                        "Петров Пётр Петрович",
                        101, 1, "Программист",
                        BigDecimal.valueOf(3500),
                        LocalDate.of(2019, 5, 15),
                        LocalDate.of(2024, 8, 20)
                ),

                new Employee(
                        "Сидоров Алексей Олегович",
                        105, 3, "Бухгалтер",
                        BigDecimal.valueOf(2200),
                        LocalDate.of(2021, 1, 12),
                        LocalDate.of(2025, 4, 10)
                ),

                new Employee(
                        "Козлов Андрей Сергеевич",
                        102, 2, "Инженер",
                        BigDecimal.valueOf(2700),
                        LocalDate.of(2018, 9, 1),
                        LocalDate.of(2023, 12, 15)
                ),

                new Employee(
                        "Александров Максим Игоревич",
                        104, 1, "Программист",
                        BigDecimal.valueOf(4000),
                        LocalDate.of(2022, 2, 14),
                        LocalDate.of(2025, 3, 10)
                )
        );
    }

    private static void printHelp() {

        System.out.println("""
                Команды:

                fill                    - заполнить файл
                list                    - последовательный вывод
                index <поле>            - построить индекс
                asc <поле>              - вывод по возрастанию
                desc <поле>             - вывод по убыванию
                find <поле> <значение>   - точный поиск
                greater <поле> <значение> - поиск больше
                less <поле> <значение>   - поиск меньше
                delete <поле> <значение> - удаление
                help                    - список команд
                exit                    - выход

                Поля:
                name       - ФИО
                number     - табельный номер
                department - номер отдела
                position   - должность
                """);
    }
}