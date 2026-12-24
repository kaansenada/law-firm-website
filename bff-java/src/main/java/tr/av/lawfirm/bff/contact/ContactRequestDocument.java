package tr.av.lawfirm.bff.contact;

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
        Status status) {

    public static final String COLLECTION = "contact_requests";

    public enum Status { NEW, ANSWERED }

    static ContactRequestDocument newRequest(ContactRequest request, Instant now) {
        String phone = request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
        return new ContactRequestDocument(null, request.fullName().trim(), request.email().trim(), phone,
                request.message().trim(), request.privacyNoticeVersion(), now, now, Status.NEW);
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "ContactRequestDocument[id=" + id + ", privacyNoticeVersion=" + privacyNoticeVersion
                + ", createdAt=" + createdAt + ", status=" + status + "]";
    }
}
