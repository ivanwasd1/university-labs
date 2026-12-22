package lab;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

interface Meetings extends JpaRepository<Meeting, Long> {
    List<Meeting> findByStatus(Meeting.Status status);
    List<Meeting> findBySenderOrRecipientOrderById(String sender, String recipient);
}
