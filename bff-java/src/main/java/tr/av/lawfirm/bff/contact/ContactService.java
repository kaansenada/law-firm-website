package tr.av.lawfirm.bff.contact;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.bff.privacy.PrivacyNoticeService;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final ContactRequestRepository repository;
    private final PrivacyNoticeService privacyNotices;
    private final ContactNotifier notifier;
    private final Clock clock;

    public ContactService(ContactRequestRepository repository, PrivacyNoticeService privacyNotices,
            ContactNotifier notifier, Clock clock) {
        this.repository = repository;
        this.privacyNotices = privacyNotices;
        this.notifier = notifier;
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
        ContactRequestDocument saved = repository.save(
                ContactRequestDocument.newRequest(request, now, notifier.enabled()));
        log.info("contact_request.accepted id={}", saved.id());

        deliverNotification(saved);
    }

    boolean deliverNotification(ContactRequestDocument saved) {
        try {
            if (!notifier.notifyFirm(saved)) {
                return false;
            }
        } catch (RuntimeException ex) {
            // WHY: the request is already stored, so a mail failure still answers 202; mail exception messages can echo addresses, so only the type is logged.
            log.warn("contact_request.notification_failed id={} type={}", saved.id(), ex.getClass().getName());
            return false;
        }
        log.info("contact_request.notification_sent id={}", saved.id());
        try {
            repository.clearNotification(saved.id());
            return true;
        } catch (RuntimeException ex) {
            // WHY: the mail is out, so the visitor still gets 202; the retry may send a duplicate, which is accepted.
            log.warn("contact_request.notification_clear_failed id={} type={}", saved.id(), ex.getClass().getName());
            return false;
        }
    }
}
