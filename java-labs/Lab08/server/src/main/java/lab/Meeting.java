package lab;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor
class Meeting {
    enum Status { PENDING, CONFIRMED, DECLINED, CANCELLED, EXPIRED }

    @Id @GeneratedValue
    private Long id;
    private String sender;
    private String recipient;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private boolean senderAccepted;
    private boolean recipientAccepted;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    Meeting(String sender, String recipient, Slot slot) {
        this.sender = sender;
        this.recipient = recipient;
        startsAt = slot.start();
        endsAt = slot.end();
    }

    boolean includes(String name) {
        return sender.equals(name) || recipient.equals(name);
    }

    Slot slot() {
        return new Slot(startsAt, endsAt);
    }

    void confirm(String user) {
        if (sender.equals(user)) senderAccepted = true;
        if (recipient.equals(user)) recipientAccepted = true;
        if (senderAccepted && recipientAccepted) status = Status.CONFIRMED;
    }

    void close(Status reason) {
        status = reason;
    }

    Event event() {
        String description = sender + " ↔ " + recipient + ". " + switch (status) {
            case PENDING -> "Ждём ответ от " + (senderAccepted ? recipient :
                    recipientAccepted ? sender : sender + " и " + recipient)
                    + ". Команды yes " + id + " / no " + id;
            case CONFIRMED -> "Встреча назначена";
            case DECLINED -> "Участник отказался";
            case CANCELLED -> "Время больше недоступно";
            case EXPIRED -> "Время ответа истекло";
        };
        return new Event(status.name(), id, slot(), description);
    }
}
