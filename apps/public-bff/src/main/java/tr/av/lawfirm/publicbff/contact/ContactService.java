package tr.av.lawfirm.publicbff.contact;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.publicbff.privacy.PrivacyNoticeService;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final ContactRequestRepository repository;
    private final PrivacyNoticeService privacyNotices;
    private final ContactNotifier notifier;
    private final ContactNotificationDelivery delivery;
    private final Clock clock;

    public ContactService(ContactRequestRepository repository, PrivacyNoticeService privacyNotices,
            ContactNotifier notifier, ContactNotificationDelivery delivery, Clock clock) {
        this.repository = repository;
        this.privacyNotices = privacyNotices;
        this.notifier = notifier;
        this.delivery = delivery;
        this.clock = clock;
    }

    public void submit(ContactRequest request) {
        if (request.honeypotFilled()) {
            log.info("contact_request.honeypot_triggered");
            return;
        }
        if (!privacyNotices.isCurrent(request.privacyNoticeVersion())) {
            // WHY: the version is a validated yyyy-MM token, not personal data, so it may be logged.
            log.info("contact_request.notice_version_mismatch sent={} current={}",
                    request.privacyNoticeVersion(), privacyNotices.currentVersion());
            throw new NoticeVersionMismatchException();
        }

        // WHY: MongoDB stores milliseconds, so the saved and returned values agree.
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        boolean notifyFirm = notifier.enabled();
        ContactRequestDocument saved = repository.save(
                ContactRequestDocument.newRequest(request, now, notifyFirm));
        log.info("contact_request.accepted id={}", saved.id());

        if (notifyFirm) {
            delivery.deliverInBackground(saved);
        }
    }
}
