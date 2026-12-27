package tr.av.lawfirm.staffbff.message;

import java.time.Instant;

public record Message(String id, String fullName, String email, String phone, String message, Instant createdAt,
        MessageStatus status) {

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "Message[id=" + id + "]";
    }
}
