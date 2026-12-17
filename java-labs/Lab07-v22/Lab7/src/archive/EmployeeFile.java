package archive;

import java.io.*;
import java.util.*;
import java.util.function.BiConsumer;

public class EmployeeFile implements Closeable {

    private final RandomAccessFile file;

    private static final int MAX_RECORD_SIZE = 1024 * 1024;

    private final Map<IndexField, NavigableMap<String, List<Long>>> indexes =
            new EnumMap<>(IndexField.class);

    public EmployeeFile(String filename) throws IOException {
        file = new RandomAccessFile(filename, "rw");
    }

    // Заполнение файла
    public void fill(List<Employee> employees) throws IOException {
        indexes.clear();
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

    // Последовательный вывод без сортировки
    public void printAll() throws IOException {

        scan((offset, employee) -> System.out.println(employee));
    }

    // Построение индекса
    public NavigableMap<String, List<Long>> index(IndexField field)
            throws IOException {

        if (indexes.containsKey(field))
            return indexes.get(field);

        NavigableMap<String, List<Long>> index =
                new TreeMap<>(field.comparator());

        scan((offset, employee) -> {

            String key = field.getKey(employee);

            index.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(offset);
        });

        indexes.put(field, index);

        return index;
    }

    // Вывод объектов по указанным позициям
    private void printOffsets(List<Long> offsets) throws IOException {

        for (long offset : offsets) {
            System.out.println(read(offset));
        }
    }

    // Вывод объектов из индекса
    private void printIndexValues(
            NavigableMap<String, List<Long>> index
    ) throws IOException {

        if (index.isEmpty()) {
            System.out.println("Записи не найдены");
            return;
        }

        for (List<Long> offsets : index.values()) {
            printOffsets(offsets);
        }
    }

    // Вывод по возрастанию или убыванию
    public void printSorted(IndexField field, boolean ascending)
            throws IOException {

        NavigableMap<String, List<Long>> index = index(field);

        printIndexValues(
                ascending ? index : index.descendingMap()
        );
    }

    // Поиск по точному значению
    public void find(IndexField field, String value)
            throws IOException {

        String key = field.parseKey(value);

        List<Long> offsets = index(field).get(key);

        if (offsets == null) {
            System.out.println("Записи не найдены");
            return;
        }

        printOffsets(offsets);
    }

    // Поиск по индексу больше указанного
    public void findGreater(IndexField field, String value)
            throws IOException {

        String key = field.parseKey(value);

        printIndexValues(index(field).tailMap(key, false));
    }

    // Поиск по индексу меньше указанного
    public void findLess(IndexField field, String value)
            throws IOException {

        String key = field.parseKey(value);

        printIndexValues(index(field).headMap(key, false));
    }

    // Логическое удаление записей
    public int delete(IndexField field, String value)
            throws IOException {

        String key = field.parseKey(value);

        List<Long> offsets = index(field).get(key);

        if (offsets == null)
            return 0;

        indexes.clear();

        for (long offset : offsets) {
            file.seek(offset);
            file.writeBoolean(false);
        }

        return offsets.size();
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}