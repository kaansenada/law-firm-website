package tr.av.lawfirm.contactservice.contact;

import tr.av.lawfirm.contactservice.common.MailFailures;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tr.av.lawfirm.contactservice.contact.ContactNotificationDelivery.Outcome;
import tr.av.lawfirm.contactservice.contact.ContactRequestRepository.PendingNotification;

@Component
public class ContactNotificationRetry {

    private static final Logger log = LoggerFactory.getLogger(ContactNotificationRetry.class);

    static final int BATCH_SIZE = 20;

    private final ContactRequestRepository repository;
    private final ContactNotificationDelivery delivery;
    private final ContactNotifier notifier;
    private final Clock clock;

    public ContactNotificationRetry(ContactRequestRepository repository, ContactNotificationDelivery delivery,
            ContactNotifier notifier, Clock clock) {
        this.repository = repository;
        this.delivery = delivery;
        this.notifier = notifier;
        this.clock = clock;
    }

    public void retryPending() {
        if (!notifier.enabled()) {
            return;
        }
        try {
            retryBatch(clock.instant());
        } catch (RuntimeException ex) {
            // WHY: the scheduler would log the whole exception, and its message could quote a stored document.
            log.warn("contact_request.notification_retry_failed type={}", MailFailures.types(ex));
        }
    }

    private void retryBatch(Instant startedAt) {
        // WHY: just after this run's cutoff in MongoDB's milliseconds, so a postponed request waits for the next run.
        Instant nextRun = startedAt.plusMillis(1);
        for (int i = 0; i < BATCH_SIZE; i++) {
            // WHY: read one at a time, so a request deleted during the batch is not mailed from a stale list.
            Optional<PendingNotification> next =
                    repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(startedAt);
            if (next.isEmpty()) {
                return;
            }
            String id = next.get().getId();
            Outcome outcome = attempt(id);
            if (outcome != Outcome.DONE) {
                repository.postponeNotification(id, nextRun);
            }
            if (outcome == Outcome.SERVER_UNAVAILABLE) {
                return;
            }
        }
    }

    private Outcome attempt(String id) {
        Optional<ContactRequestDocument> request;
        try {
            request = repository.findById(id);
        } catch (RuntimeException ex) {
            // WHY: one unreadable document must not block the others; if MongoDB itself is down, postponing it ends the batch.
            log.warn("contact_request.notification_unreadable id={} type={}", id, MailFailures.types(ex));
            return Outcome.RETRY_LATER;
        }
        return request.map(delivery::deliver).orElse(Outcome.DONE);
    }
}
