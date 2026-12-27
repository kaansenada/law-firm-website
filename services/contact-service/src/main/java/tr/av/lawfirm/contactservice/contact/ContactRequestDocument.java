package tr.av.lawfirm.contactservice.contact;

import java.time.Duration;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = ContactRequestDocument.COLLECTION)
public record ContactRequestDocument(
        @Id String id,
        String fullName,
        String email,
        String phone,
        String message,
        String privacyNoticeVersion,
        Instant acknowledgedAt,
        Instant createdAt,
        Status status,
        Instant notificationDueAt) {

    public static final String COLLECTION = "contact_requests";

    // WHY: each SMTP step may take its full 5 s timeout and a send has about a dozen, so the retry must not start earlier.
    static final Duration FIRST_ATTEMPT_GRACE = Duration.ofMinutes(2);

    public enum Status { NEW, ANSWERED }

    static ContactRequestDocument newRequest(NewContactRequest request, Instant now, boolean notificationPending) {
        return new ContactRequestDocument(null, request.fullName(), request.email(), request.phone(),
                request.message(), request.privacyNoticeVersion(), now, now, Status.NEW,
                notificationPending ? now.plus(FIRST_ATTEMPT_GRACE) : null);
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "ContactRequestDocument[id=" + id + ", privacyNoticeVersion=" + privacyNoticeVersion
                + ", createdAt=" + createdAt + ", status=" + status
                + ", notificationDueAt=" + notificationDueAt + "]";
    }
}
