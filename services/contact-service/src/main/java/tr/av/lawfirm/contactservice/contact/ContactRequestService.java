package tr.av.lawfirm.contactservice.contact;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tr.av.lawfirm.contactservice.privacy.PrivacyNoticeService;

@Service
public class ContactRequestService {

    private static final Logger log = LoggerFactory.getLogger(ContactRequestService.class);

    static final int PAGE_SIZE = 20;

    // WHY: the id breaks ties, or two requests of the same millisecond could swap between pages.
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ContactRequestRepository repository;
    private final MongoTemplate mongo;
    private final PrivacyNoticeService privacyNotices;
    private final ContactNotifier notifier;
    private final ContactNotificationDelivery delivery;
    private final Clock clock;

    public ContactRequestService(ContactRequestRepository repository, MongoTemplate mongo,
            PrivacyNoticeService privacyNotices, ContactNotifier notifier, ContactNotificationDelivery delivery,
            Clock clock) {
        this.repository = repository;
        this.mongo = mongo;
        this.privacyNotices = privacyNotices;
        this.notifier = notifier;
        this.delivery = delivery;
        this.clock = clock;
    }

    public String store(NewContactRequest request) {
        if (!privacyNotices.isCurrent(request.privacyNoticeVersion())) {
            // WHY: the version is a validated yyyy-MM token, not personal data, so it may be logged.
            log.info("contact_request.notice_version_mismatch sent={} current={}",
                    request.privacyNoticeVersion(), privacyNotices.currentVersion());
            throw new ResponseStatusException(HttpStatus.CONFLICT);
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
        return saved.id();
    }

    public ContactRequestPage page(ContactRequestDocument.Status status, int page) {
        Page<ContactRequestDocument> found =
                repository.findByStatus(status, PageRequest.of(page - 1, PAGE_SIZE, NEWEST_FIRST));
        return new ContactRequestPage(found.stream().map(ContactRequestDetail::of).toList(),
                found.getTotalElements());
    }

    public Optional<ContactRequestDetail> find(String id) {
        return repository.findById(id).map(ContactRequestDetail::of);
    }

    // WHY: only the status is written, so a pending email is untouched; matched, not modified, so a repeat succeeds.
    public boolean setStatus(String id, ContactRequestDocument.Status status) {
        return mongo.updateFirst(Query.query(Criteria.where("id").is(id)), Update.update("status", status),
                ContactRequestDocument.class).getMatchedCount() > 0;
    }
}
