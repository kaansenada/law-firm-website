package tr.av.lawfirm.bff.contact;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ContactNotificationRetry {

    private static final Logger log = LoggerFactory.getLogger(ContactNotificationRetry.class);

    static final int BATCH_SIZE = 20;

    private final ContactRequestRepository repository;
    private final ContactService service;
    private final ContactNotifier notifier;
    private final Clock clock;

    public ContactNotificationRetry(ContactRequestRepository repository, ContactService service,
            ContactNotifier notifier, Clock clock) {
        this.repository = repository;
        this.service = service;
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
            log.warn("contact_request.notification_retry_failed type={}", ex.getClass().getName());
        }
    }

    private void retryBatch(Instant startedAt) {
        for (int i = 0; i < BATCH_SIZE; i++) {
            // WHY: read one at a time, so a request deleted during the batch is not mailed from a stale list.
            Optional<ContactRequestDocument> next =
                    repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(startedAt);
            if (next.isEmpty()) {
                return;
            }
            if (!service.deliverNotification(next.get())) {
                // WHY: back of the queue, so one mail the server always rejects cannot block the others forever.
                repository.postponeNotification(next.get().id(), clock.instant());
                return;
            }
        }
    }
}
