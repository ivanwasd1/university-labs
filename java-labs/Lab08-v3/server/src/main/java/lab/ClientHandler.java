package lab;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.net.Socket;
import java.util.concurrent.LinkedBlockingQueue;

import static java.nio.charset.StandardCharsets.UTF_8;
import static lab.Json.MAPPER;

@Slf4j
@RequiredArgsConstructor
class ClientHandler implements Runnable {
    private final Socket socket;
    private final SessionHub hub;
    private final LinkedBlockingQueue<Event> outgoing = new LinkedBlockingQueue<>();
    String name;

    void send(Event event) {
        outgoing.add(event);
    }

    @Override public void run() {
        Thread writer = Thread.startVirtualThread(this::writeLoop);
        try {
            var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            String line;
            while ((line = in.readLine()) != null) {
                try {
                    hub.handle(this, MAPPER.readValue(line, Request.class));
                } catch (JsonProcessingException e) {
                    send(Event.error("Неверный JSON, команда или формат времени"));
                } catch (IllegalArgumentException e) {
                    send(Event.error(e.getMessage()));
                } catch (RuntimeException e) {
                    log.error("Ошибка обработки команды", e);
                    send(Event.error("Внутренняя ошибка сервера"));
                }
            }
        } catch (IOException e) {
            log.debug("Клиент отключён", e);
        } finally {
            hub.disconnect(this);
            writer.interrupt();
            try { socket.close(); } catch (IOException e) { log.debug("Ошибка закрытия", e); }
        }
    }

    private void writeLoop() {
        try (socket; var out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8))) {
            while (!Thread.currentThread().isInterrupted()) {
                out.write(MAPPER.writeValueAsString(outgoing.take()));
                out.newLine();
                out.flush();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            log.debug("Соединение закрыто", e);
        }
    }
}
