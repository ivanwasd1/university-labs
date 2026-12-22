package lab;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.*;

@Slf4j
@Component
@RequiredArgsConstructor
class TcpServer implements CommandLineRunner {
    private final SessionHub hub;
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
    @Value("${meeting.port}") private int port;
    @Value("${meeting.host}") private String host;
    private ServerSocket listener;

    @Override public void run(String... args) throws IOException {
        listener = new ServerSocket(port, 50, InetAddress.getByName(host));
        System.out.println("TCP-сервер запущен: " + host + ":" + port());
        Thread.ofPlatform().name("tcp-accept").start(this::acceptLoop);
    }

    int port() {
        return listener.getLocalPort();
    }

    private void acceptLoop() {
        try {
            while (!listener.isClosed()) {
                Socket socket = listener.accept();
                pool.submit(new ClientHandler(socket, hub));
            }
        } catch (IOException e) {
            if (!listener.isClosed()) log.error("Ошибка приёма соединения", e);
        }
    }

    @PreDestroy
    void stop() throws IOException {
        if (listener != null) listener.close();
        pool.shutdownNow();
    }
}
