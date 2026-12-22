package archive;

import java.io.*;
import java.util.*;
import java.util.function.BiConsumer;

public class EmployeeFile implements Closeable {

    private final RandomAccessFile file;

    private static final int MAX_RECORD_SIZE = 1024 * 1024;

    public EmployeeFile(String filename) throws IOException {
        file = new RandomAccessFile(filename, "rw");
    }

    // Заполнение файла
    public void fill(List<Employee> employees) throws IOException {
        file.setLength(0);

        for (Employee employee : employees) {
            write(employee);
        }
    }

    // Сериализация и запись объекта
    private void write(Employee employee) throws IOException {

        byte[] data;

        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ObjectOutputStream output = new ObjectOutputStream(bytes)) {

            output.writeObject(employee);
            output.flush();
            data = bytes.toByteArray();
        }

        if (data.length > MAX_RECORD_SIZE)
            throw new IOException("Слишком большой объект");

        file.seek(file.length());

        file.writeBoolean(true);
        file.writeInt(data.length);
        file.write(data);
    }

    // Чтение записи с текущей позиции
    private Employee readRecord() throws IOException {

        int active = file.readUnsignedByte();
        int length = file.readInt();

        if (active != 0 && active != 1)
            throw new IOException("Повреждён признак записи");

        if (length <= 0 || length > MAX_RECORD_SIZE ||
                length > file.length() - file.getFilePointer()) {

            throw new IOException("Некорректный размер записи");
        }

        // Пропускаем удалённую запись
        if (active == 0) {
            file.seek(file.getFilePointer() + length);
            return null;
        }

        byte[] data = new byte[length];
        file.readFully(data);

        try (ObjectInputStream input = new ObjectInputStream(
                new ByteArrayInputStream(data))) {

            input.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "maxdepth=12;maxarray=100000;archive.Employee;java.math.*;java.time.*;java.lang.Number;!*"));
            Object object = input.readObject();

            if (!(object instanceof Employee employee))
                throw new IOException("Некорректный тип объекта");

            return employee;

        } catch (ClassNotFoundException e) {
            throw new IOException("Класс объекта не найден", e);
        }
    }

    // Чтение объекта по его позиции в файле
    public Employee read(long offset) throws IOException {

        if (offset < 0 || offset >= file.length())
            throw new IOException("Некорректная позиция в файле");

        file.seek(offset);

        Employee employee = readRecord();

        if (employee == null)
            throw new IOException("Запись удалена");

        return employee;
    }

    // Последовательный обход файла
    private void scan(BiConsumer<Long, Employee> action)
            throws IOException {

        file.seek(0);

        while (file.getFilePointer() < file.length()) {

            long offset = file.getFilePointer();
            Employee employee = readRecord();

            if (employee != null) {
                action.accept(offset, employee);
            }
        }
    }

    // Сохраняем адрес вместе с работником, чтобы редактировать выбранную строку.
    public record Row(long offset, Employee employee) {}

    public List<Row> all() throws IOException {
        List<Row> rows = new ArrayList<>();
        scan((offset, employee) -> rows.add(new Row(offset, employee)));
        return rows;
    }

    // Для небольшого архива достаточно одного индекса по выбранному полю.
    public NavigableMap<String, List<Long>> index(IndexField field) throws IOException {
        NavigableMap<String, List<Long>> index = new TreeMap<>(field.comparator());
        scan((offset, employee) -> index.computeIfAbsent(field.getKey(employee),
                key -> new ArrayList<>()).add(offset));
        return index;
    }

    public List<Row> query(IndexField field, String operation, String value) throws IOException {
        var map = index(field);
        if (operation.equals("↓")) map = map.descendingMap();
        if (!operation.equals("↑") && !operation.equals("↓")) {
            String key = field.parseKey(value);
            map = switch (operation) {
                case "=" -> map.subMap(key, true, key, true);
                case ">" -> map.tailMap(key, false);
                case "<" -> map.headMap(key, false);
                default -> throw new IllegalArgumentException("Неизвестная операция");
            };
        }
        List<Row> rows = new ArrayList<>();
        for (List<Long> offsets : map.values()) {
            for (long offset : offsets) rows.add(new Row(offset, read(offset)));
        }
        return rows;
    }

    public void save(Row old, Employee employee) throws IOException {
        String number = String.valueOf(employee.personnelNumber());
        for (long offset : index(IndexField.NUMBER).getOrDefault(number, List.of())) {
            if (old == null || old.offset() != offset)
                throw new IllegalArgumentException("Такой табельный номер уже есть");
        }
        // Размер записи может измениться. Добавляем новую и помечаем старую.
        write(employee);
        if (old != null) delete(old.offset());
    }

    public void delete(long offset) throws IOException {
        file.seek(offset);
        file.writeBoolean(false);
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}

