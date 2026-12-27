package tr.av.lawfirm.contactservice.contact;

import java.time.Instant;

public record ContactRequestDetail(
        String id,
        String fullName,
        String email,
        String phone,
        String message,
        String privacyNoticeVersion,
        Instant createdAt,
        ContactRequestDocument.Status status,
        boolean notificationPending) {

    static ContactRequestDetail of(ContactRequestDocument stored) {
        return new ContactRequestDetail(stored.id(), stored.fullName(), stored.email(), stored.phone(),
                stored.message(), stored.privacyNoticeVersion(), stored.createdAt(), stored.status(),
                stored.notificationDueAt() != null);
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "ContactRequestDetail[id=" + id + ", privacyNoticeVersion=" + privacyNoticeVersion
                + ", createdAt=" + createdAt + ", status=" + status
                + ", notificationPending=" + notificationPending + "]";
    }
}
