package lab;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

import static java.nio.charset.StandardCharsets.UTF_8;
import static lab.Json.MAPPER;
import static lab.Request.Command.*;

public class Client {
    private static final String HELP = """
            add 1 10:00 12:00   добавить время на завтра (0 — сегодня, 2 — послезавтра)
            show                показать локальное расписание
            remove 1            удалить интервал по номеру из show
            users               показать зарегистрированных клиентов
            meet bob 60         предложить встречу с bob на 60 минут
            yes 1 / no 1        принять / отклонить предложение №1
            list                показать мои встречи и заявки
            help / exit         справка / выход""";

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Запуск: java -jar client.jar <имя> [хост] [порт]");
            return;
        }
        try {
            String host = args.length > 1 ? args[1] : "127.0.0.1";
            int port = args.length > 2 ? Integer.parseInt(args[2]) : 9090;
            try (var socket = new Socket(host, port);
                 var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
                 var out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8))) {
                var storage = new ScheduleStorage(args[0]);
                send(out, Request.login(args[0], storage.slots()));
                Event first = read(in);
                show(first);
                if (!first.type().equals("WELCOME")) return;
                System.out.println(HELP);
                storage.show();
                // Основной поток принимает уведомления, пока второй ждёт ввод с клавиатуры.
                Thread.ofPlatform().daemon().start(() -> console(socket, out, storage));
                try {
                    while (!socket.isClosed()) show(read(in));
                } catch (IOException e) {
                    if (!socket.isClosed()) throw e;
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Ошибка: " + e.getMessage());
        }
    }

    private static Event read(BufferedReader in) throws IOException {
        String line = in.readLine();
        if (line == null) throw new EOFException("Сервер закрыл соединение");
        return MAPPER.readValue(line, Event.class);
    }

    private static void show(Event event) {
        String details = event.slot() == null ? "" : " №" + event.id() + " " + event.slot();
        System.out.println("[" + event.type() + "]" + details + " " + event.text());
    }

    private static void send(BufferedWriter out, Request request) throws IOException {
        out.write(MAPPER.writeValueAsString(request));
        out.newLine();
        out.flush();
    }

    private static void console(Socket socket, BufferedWriter out, ScheduleStorage storage) {
        try (socket; var scanner = new Scanner(System.in, UTF_8)) {
            while (scanner.hasNextLine()) {
                String[] parts = scanner.nextLine().strip().split("\\s+");
                try {
                    switch (parts[0]) {
                        case "exit" -> { return; }
                        case "help" -> System.out.println(HELP);
                        case "show" -> storage.show();
                        case "add" -> {
                            storage.add(Integer.parseInt(parts[1]), parts[2], parts[3]);
                            send(out, Request.sync(storage.slots()));
                        }
                        case "remove" -> {
                            storage.remove(Integer.parseInt(parts[1]));
                            send(out, Request.sync(storage.slots()));
                        }
                        case "users" -> send(out, Request.command(USERS, 0));
                        case "list" -> send(out, Request.command(LIST, 0));
                        case "meet" -> send(out, Request.invite(parts[1], Integer.parseInt(parts[2])));
                        case "yes", "no" -> send(out, Request.command(
                                parts[0].equals("yes") ? CONFIRM : DECLINE, Long.parseLong(parts[1])));
                        default -> System.out.println("Введите help для справки");
                    }
                } catch (IndexOutOfBoundsException | NumberFormatException | java.time.DateTimeException e) {
                    System.out.println("Проверьте аргументы команды. Справка: help");
                } catch (IllegalArgumentException e) {
                    System.out.println(e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Ошибка ввода или записи: " + e.getMessage());
        }
    }
}
