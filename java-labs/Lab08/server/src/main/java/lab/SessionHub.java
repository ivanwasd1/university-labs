package lab;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
class SessionHub {
    private final MeetingService service;
    private final Map<String, ClientHandler> sessions = new HashMap<>();

    // Один монитор охватывает и проверку, и завершение транзакции Spring.
    // Сетевые операции выполняются в других потоках за пределами монитора.
    synchronized void handle(ClientHandler client, Request request) {
        if (request == null || request.type() == null)
            throw new IllegalArgumentException("Нет типа команды");
        boolean login = request.type() == Request.Command.LOGIN;
        String name = client.name;
        if (login) {
            name = request.user();
            if (name == null || !name.matches("[a-zA-Zа-яА-ЯёЁ0-9_-]{1,32}"))
                throw new IllegalArgumentException("Некорректное имя");
            if (client.name != null || sessions.containsKey(name))
                throw new IllegalArgumentException("Этот пользователь уже подключён");
        } else if (name == null) {
            throw new IllegalArgumentException("Сначала выполните LOGIN");
        }
        var deliveries = service.process(name, request);
        if (login) {
            client.name = name;
            sessions.put(name, client);
        }
        for (var delivery : deliveries) {
            ClientHandler target = sessions.get(delivery.user());
            if (target != null) target.send(delivery.event());
        }
    }

    synchronized void disconnect(ClientHandler client) {
        sessions.remove(client.name, client);
    }
}
