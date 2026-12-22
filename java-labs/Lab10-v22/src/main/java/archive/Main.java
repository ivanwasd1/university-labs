package archive;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class Main extends JPanel {
    private static final String[] COLUMNS =
            {"ФИО", "Табельный №", "Отдел", "Должность", "Оклад", "Приём", "Увольнение"};
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField[] inputs = new JTextField[COLUMNS.length];
    private final JComboBox<IndexField> field = new JComboBox<>(IndexField.values());
    private final JTextField key = new JTextField(15);
    private final JLabel status = new JLabel();
    private final JLabel title = new JLabel();
    private final JLabel editor = new JLabel();
    private List<EmployeeFile.Row> rows = List.of();
    private Path path;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(new javax.swing.plaf.nimbus.NimbusLookAndFeel());
            } catch (UnsupportedLookAndFeelException ignored) {
                // На остальных системах используем стандартный стиль Swing.
            }
            JFrame frame = new JFrame("Архив работников");
            Main app = new Main(Path.of("employees10.dat"));
            frame.setJMenuBar(app.menu());
            frame.setContentPane(app);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(970, 580));
            frame.setSize(1110, 650);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    Main(Path initial) {
        super(new BorderLayout(0, 14));
        setBorder(BorderFactory.createEmptyBorder(15, 20, 12, 20));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        title.setForeground(new Color(29, 59, 96));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.add(title, BorderLayout.NORTH);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        tools.add(new JLabel("Индекс"));
        tools.add(field);
        tools.add(key);
        key.addActionListener(e -> search("="));
        key.setToolTipText("Введите значение и нажмите Enter для точного поиска");
        for (String op : List.of("=", ">", "<", "↑", "↓")) {
            tools.add(button(op, switch (op) {
                case "=" -> "Найти точное совпадение";
                case ">" -> "Значения строго больше указанного";
                case "<" -> "Значения строго меньше указанного";
                case "↑" -> "Все записи по возрастанию индекса";
                default -> "Все записи по убыванию индекса";
            }, () -> search(op)));
        }
        tools.add(button("Показать все", "Восстановить порядок записей в файле", this::reload));
        top.add(tools, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(29);
        table.setShowGrid(false);
        table.setGridColor(new Color(221, 228, 235));
        table.setSelectionBackground(new Color(207, 230, 250));
        table.setSelectionForeground(Color.BLACK);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 32));
        table.getColumnModel().getColumn(0).setPreferredWidth(215);
        table.getColumnModel().getColumn(3).setPreferredWidth(120);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) editSelected();
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll, BorderLayout.CENTER);
        add(form(), BorderLayout.SOUTH);

        path = initial;
        boolean firstRun = Files.notExists(initial);
        run(() -> {
            open(initial);
            if (firstRun) fill();
        });
    }

    private JPanel form() {
        JPanel bottom = new JPanel(new BorderLayout(0, 7));
        JPanel grid = new JPanel(new GridLayout(2, 4, 14, 8));
        for (int i = 0; i < inputs.length; i++) {
            JPanel cell = new JPanel(new BorderLayout(0, 4));
            inputs[i] = new JTextField();
            String hint = i >= 5 ? " (ГГГГ-ММ-ДД)" : "";
            cell.add(new JLabel(COLUMNS[i] + hint), BorderLayout.NORTH);
            cell.add(inputs[i], BorderLayout.CENTER);
            grid.add(cell);
        }
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        buttons.add(button("Новая запись", "Очистить форму для добавления", this::clear));
        buttons.add(button("Сохранить", "Записать данные формы в файл", this::save));
        buttons.add(button("Удалить", "Удалить выбранного работника", this::deleteSelected));
        JPanel heading = new JPanel(new BorderLayout());
        heading.add(editor, BorderLayout.CENTER);
        heading.add(buttons, BorderLayout.EAST);
        bottom.add(heading, BorderLayout.NORTH);
        bottom.add(grid, BorderLayout.CENTER);
        status.setForeground(new Color(40, 77, 114));
        bottom.add(status, BorderLayout.SOUTH);
        return bottom;
    }

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu files = new JMenu("Файл");
        JMenu actions = new JMenu("Записи");
        item(files, "Открыть…", () -> choose(false));
        item(files, "Создать…", () -> choose(true));
        item(files, "Выход", () -> SwingUtilities.getWindowAncestor(this).dispose());
        item(actions, "Заполнить тестовыми данными", () -> {
            if (confirm("Заменить все записи в файле " + path + " пятью примерами?")) fill();
        });
        item(actions, "Удалить по индексу…", this::deleteByIndex);
        item(actions, "Показать все", this::reload);
        bar.add(files);
        bar.add(actions);
        return bar;
    }

    // Обработчики кнопок и меню используют одну точку обработки ошибок.
    @FunctionalInterface
    private interface Command { void execute() throws IOException; }

    private void run(Command command) {
        try {
            command.execute();
        } catch (IOException | IllegalArgumentException e) {
            status.setText("Ошибка: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Проверьте данные", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void item(JMenu menu, String text, Command command) {
        menu.add(text).addActionListener(e -> run(command));
    }

    private JButton button(String name, String help, Command command) {
        JButton button = new JButton(name);
        button.setToolTipText(help);
        button.addChangeListener(e -> {
            if (button.getModel().isRollover()) status.setText(help);
        });
        button.addActionListener(e -> run(command));
        return button;
    }

    private void choose(boolean create) throws IOException {
        JFileChooser chooser = new JFileChooser(".");
        int answer = create ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (answer != JFileChooser.APPROVE_OPTION) return;
        Path selected = chooser.getSelectedFile().toPath();
        if (create) Files.createFile(selected);
        else if (!Files.isRegularFile(selected)) throw new IOException("Файл не найден");
        open(selected);
    }

    private void open(Path selected) throws IOException {
        try (var file = new EmployeeFile(selected.toString())) {
            List<EmployeeFile.Row> data = file.all();
            path = selected;
            title.setToolTipText(path.toAbsolutePath().toString());
            showRows(data);
        }
    }

    private void reload() throws IOException {
        key.setText("");
        open(path);
    }

    private IndexField index() {
        return (IndexField) field.getSelectedItem();
    }

    private void search(String operation) {
        run(() -> {
            try (var file = new EmployeeFile(path.toString())) {
                showRows(file.query(index(), operation, key.getText()));
                status.setText("Индекс: " + index() + "  " + operation + "     Найдено: " + rows.size());
            }
        });
    }

    private void showRows(List<EmployeeFile.Row> data) {
        table.clearSelection();
        rows = data;
        model.setRowCount(0);
        for (var row : rows) {
            Employee e = row.employee();
            model.addRow(new Object[]{e.fullName(), e.personnelNumber(), e.departmentNumber(),
                    e.position(), e.salary(), e.hireDate(), e.dismissalDate()});
        }
        title.setText("Работники   ·   " + path.getFileName() + "   ·   " + rows.size());
        clear();
    }

    private void clear() {
        table.clearSelection();
        for (var input : inputs) input.setText("");
        editor.setText("Новый работник");
        status.setText("Выберите строку для редактирования. Если работник ещё работает, оставьте увольнение пустым.");
    }

    private void editSelected() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        for (int i = 0; i < inputs.length; i++) {
            Object value = model.getValueAt(row, i);
            inputs[i].setText(value == null ? "" : value.toString());
        }
        editor.setText("Изменение записи № " + inputs[1].getText());
        status.setText("Измените поля и нажмите «Сохранить». Для добавления нажмите «Новая запись».");
    }

    private String text(int i) { return inputs[i].getText().strip(); }

    private Employee readForm() {
        try {
            return new Employee(text(0), Integer.parseInt(text(1)), Integer.parseInt(text(2)),
                    text(3), new BigDecimal(text(4).replace(',', '.')), LocalDate.parse(text(5)),
                    text(6).isEmpty() ? null : LocalDate.parse(text(6)));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Проверьте табельный номер, номер отдела и оклад.");
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Проверьте даты. Пример: 2025-03-19.");
        }
    }

    private void save() throws IOException {
        int row = table.getSelectedRow();
        Employee employee = readForm();
        try (var file = new EmployeeFile(path.toString())) {
            file.save(row < 0 ? null : rows.get(row), employee);
        }
        reload();
        status.setText("Запись сохранена: " + employee.fullName());
    }

    private boolean confirm(String question) {
        return JOptionPane.showConfirmDialog(this, question, "Подтверждение",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void deleteSelected() throws IOException {
        int i = table.getSelectedRow();
        if (i < 0) throw new IllegalArgumentException("Выберите работника в таблице.");
        var row = rows.get(i);
        if (!confirm("Удалить запись о работнике " + row.employee().fullName() + "?")) return;
        try (var file = new EmployeeFile(path.toString())) {
            file.delete(row.offset());
        }
        reload();
    }

    private void deleteByIndex() throws IOException {
        try (var file = new EmployeeFile(path.toString())) {
            var matches = file.query(index(), "=", key.getText());
            if (matches.isEmpty()) throw new IllegalArgumentException("Совпадений нет");
            if (!confirm(index() + " = " + key.getText() + ". Удалить записей: " + matches.size() + "?")) return;
            for (var row : matches) file.delete(row.offset());
        }
        reload();
    }

    private void fill() throws IOException {
        try (var file = new EmployeeFile(path.toString())) {
            file.fill(List.of(
                example("Иванов Иван Иванович", 103, 2, "Инженер", 2500, "2020-03-10"),
                example("Петров Пётр Петрович", 101, 1, "Программист", 3500, "2019-05-15"),
                example("Сидоров Алексей Олегович", 105, 3, "Бухгалтер", 2200, "2021-01-12"),
                new Employee("Козлов Андрей Сергеевич", 102, 2, "Инженер", BigDecimal.valueOf(2700),
                        LocalDate.of(2018, 9, 1), LocalDate.of(2023, 12, 15)),
                example("Александров Максим Игоревич", 104, 1, "Программист", 4000, "2022-02-14")
            ));
        }
        reload();
    }

    private Employee example(String name, int number, int department, String position, int pay, String date) {
        return new Employee(name, number, department, position, BigDecimal.valueOf(pay), LocalDate.parse(date), null);
    }
}
