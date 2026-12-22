package lab6_2;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    @TempDir Path work;
    private static final String DATA_FILE = "employees_stage2.dat";

    // Отдельная JVM гарантирует, что Main не затронет рабочий файл студента.
    private String run(String... args) throws Exception {
        StringJoiner cp = new StringJoiner(File.pathSeparator);
        for (Class<?> type : List.of(Main.class, MainTest.class)) {
            cp.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        }
        for (String base : List.of("lab6/", "lab6_2/", "")) {
            var url = Main.class.getClassLoader().getResource(base + "messages_ru_RU.properties");
            if (url != null && url.getProtocol().equals("file")) {
                Path dir = Path.of(url.toURI()).getParent();
                cp.add((base.isEmpty() ? dir : dir.getParent()).toString());
            }
        }
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dfile.encoding=UTF-8", "-cp", cp.toString(), Main.class.getName()));
        command.addAll(List.of(args));
        Path log = work.resolve("log.txt");
        Process process = new ProcessBuilder(command).directory(work.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(15, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            fail("Main не завершился за 15 секунд");
        }
        String text = Files.readString(log);
        assertEquals(0, process.exitValue(), text);
        return text;
    }

    @Test
    void firstLaunchAndRestart() throws Exception {
        String text = run();
        for (String word : List.of("Менеджер", "Аналитик", "Программист", "Тестировщик",
                "Дизайнер", "99", "Зарплата должна быть больше нуля")) {
            assertTrue(text.contains(word), text);
        }
        EmployeeFileConnector file = new EmployeeFileConnector(work.resolve(DATA_FILE));
        assertEquals(4200, file.findById(3).getSalary());
        run();
        assertEquals(4000, file.findById(3).getSalary());
    }

    @Test
    void corruptFileIsReported() throws Exception {
        Files.writeString(work.resolve(DATA_FILE), "broken");
        String text = run();
        assertTrue(text.contains("Не удалось прочитать или сохранить"), text);
    }

    // Имитируем ошибку ровно в точке десериализации, без заполнения памяти.
    private static final class MemoryProbe implements Serializable {
        private static final long serialVersionUID = 1L;
        private void readObject(ObjectInputStream input) throws IOException {
            throw new OutOfMemoryError("test");
        }
    }

    @Test
    void simulatedOutOfMemoryIsReported() throws Exception {
        try (var out = new ObjectOutputStream(Files.newOutputStream(work.resolve(DATA_FILE)))) {
            out.writeObject(new MemoryProbe());
        }
        String text = run();
        assertTrue(text.contains("Недостаточно памяти"), text);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "ru,RU,Программист,дата создания,не найден",
            "be,BY,Праграміст,дата стварэння,не знойдзены",
            "en,GB,Programmer,created,No employee found"})
    void commandLineLocale(String language, String country, String role, String date, String error) throws Exception {
        String text = run(language, country);
        assertTrue(text.contains(role), text);
        assertTrue(text.contains(date), text);
        assertTrue(text.contains(error), text);
        assertTrue(text.contains("99"), text);
    }

    @Test
    void unsupportedOrIncompleteLocaleRejected() throws Exception {
        for (String[] args : List.of(new String[]{"fr", "FR"}, new String[]{"be"}, new String[]{"en","GB","x"})) {
            String text = run(args);
            assertTrue(text.contains("ru RU") && text.contains("en GB") && text.contains("be BY"), text);
            assertFalse(Files.exists(work.resolve(DATA_FILE)));
        }
    }
}
