package lab;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.*;
import java.net.Socket;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static java.nio.charset.StandardCharsets.UTF_8;
import static lab.Json.MAPPER;
import static lab.Request.Command.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"meeting.port=0", "spring.datasource.url=jdbc:h2:mem:lab8",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
class TcpServerTest {
    @Autowired TcpServer server;
    private final LocalDate tomorrow = LocalDate.now().plusDays(1);

    private Slot slot(int start, int end) {
        return new Slot(tomorrow.atTime(start, 0), tomorrow.atTime(end, 0));
    }

    private class Peer implements Closeable {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;

        Peer(String name, Slot window) throws IOException {
            socket = new Socket("127.0.0.1", server.port());
            socket.setSoTimeout(5000);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            out = new PrintWriter(socket.getOutputStream(), true, UTF_8);
            send(Request.login(name, List.of(window)));
            expect("WELCOME");
        }

        void send(Request request) throws IOException {
            out.println(MAPPER.writeValueAsString(request));
        }

        Event read() throws IOException {
            return MAPPER.readValue(in.readLine(), Event.class);
        }

        Event expect(String type) throws IOException {
            Event event = read();
            assertEquals(type, event.type(), event.toString());
            return event;
        }

        @Override public void close() throws IOException {
            socket.close();
        }
    }

    @Test void bothMustAgreeThenTimeIsBusy() throws IOException {
        try (var a = new Peer("alice", slot(10, 13)); var b = new Peer("bob", slot(11, 14));
             var c = new Peer("charlie", slot(10, 11))) {
            a.send(Request.invite("bob", 60));
            Event offer = a.expect("PENDING");
            assertEquals(slot(11, 12), offer.slot());
            assertEquals(offer, b.expect("PENDING"));
            c.send(Request.command(CONFIRM, offer.id()));
            c.expect("ERROR");
            for (int i = 0; i < 2; i++) {
                a.send(Request.command(CONFIRM, offer.id()));
                a.expect("PENDING");
                b.expect("PENDING");
            }
            b.send(Request.command(CONFIRM, offer.id()));
            a.expect("CONFIRMED");
            b.expect("CONFIRMED");
            a.send(Request.sync(List.of(slot(10, 13))));
            a.expect("SYNCED");
            a.send(Request.invite("bob", 60));
            assertEquals(slot(12, 13), a.expect("PENDING").slot());
            long id = b.expect("PENDING").id();
            b.send(Request.command(DECLINE, id));
            a.expect("DECLINED");
            b.expect("DECLINED");
        }
    }

    @Test void offlineInvitationAndScheduleReplacement() throws IOException {
        try (var a = new Peer("alex", slot(9, 12))) {
            try (var b = new Peer("bill", slot(9, 12))) {
                b.socket.shutdownOutput();
                assertNull(b.in.readLine());
            }
            a.send(Request.invite("bill", 60));
            long id = a.expect("PENDING").id();
            try (var b = new Peer("bill", slot(9, 10))) {
                assertEquals(id, b.expect("PENDING").id());
                b.send(Request.sync(List.of(slot(14, 16))));
                b.expect("SYNCED");
                b.expect("CANCELLED");
                a.expect("CANCELLED");
                a.send(Request.invite("bill", 60));
                a.expect("ERROR");
            }
        }
    }

    @Test void concurrentFinalVotesCannotDoubleBook() throws Exception {
        try (var a = new Peer("ivan", slot(10, 11)); var b = new Peer("kate", slot(10, 11));
             var c = new Peer("max", slot(10, 11)); var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (String user : List.of("kate", "max")) {
                a.send(Request.invite(user, 60));
                long id = a.expect("PENDING").id();
                a.send(Request.command(CONFIRM, id));
                a.expect("PENDING");
            }
            CyclicBarrier barrier = new CyclicBarrier(2);
            Callable<Void> voteB = vote(b, barrier);
            Callable<Void> voteC = vote(c, barrier);
            for (var future : pool.invokeAll(List.of(voteB, voteC))) future.get();
            assertEquals(Set.of("CONFIRMED", "CANCELLED"), Set.of(a.read().type(), a.read().type()));
            a.send(Request.command(LIST, 0));
            assertEquals(Set.of("CONFIRMED", "CANCELLED"), Set.of(a.read().type(), a.read().type()));
        }
    }

    private Callable<Void> vote(Peer peer, CyclicBarrier barrier) throws IOException {
        long id = peer.expect("PENDING").id();
        peer.expect("PENDING");
        return () -> {
            barrier.await(3, TimeUnit.SECONDS);
            peer.send(Request.command(CONFIRM, id));
            return null;
        };
    }
}
