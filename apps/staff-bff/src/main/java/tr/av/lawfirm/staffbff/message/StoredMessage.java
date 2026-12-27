package tr.av.lawfirm.staffbff.message;

import java.time.Instant;
import java.util.Objects;

// WHY: only what the inbox shows; the service's notice version and email state are never read.
record StoredMessage(String id, String fullName, String email, String phone, String message, Instant createdAt,
        MessageStatus status) {

    StoredMessage {
        Objects.requireNonNull(id);
        Objects.requireNonNull(fullName);
        Objects.requireNonNull(email);
        Objects.requireNonNull(message);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(status);
    }

    Message toMessage() {
        return new Message(id, fullName, email, phone, message, createdAt, status);
    }

    MessageRow toRow() {
        return new MessageRow(id, fullName, createdAt, MessageRow.previewOf(message));
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "StoredMessage[id=" + id + "]";
    }
}
