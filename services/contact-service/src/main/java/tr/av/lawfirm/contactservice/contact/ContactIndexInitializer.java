package tr.av.lawfirm.contactservice.contact;

import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;
import tr.av.lawfirm.contactservice.common.properties.ContactProperties;

// WHY: refuse to start on a TTL mismatch: keeping data longer or shorter than the KVKK retention is worse than not starting.
// WHY: InitializingBean, not SmartLifecycle, so the check runs during refresh, before the web server accepts traffic.
@Component
@EnableConfigurationProperties(ContactProperties.class)
public class ContactIndexInitializer implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(ContactIndexInitializer.class);

    static final String TTL_INDEX = "ttl_createdAt";
    static final String INBOX_INDEX = "status_createdAt";

    private final MongoTemplate mongo;
    private final Duration retention;

    public ContactIndexInitializer(MongoTemplate mongo, ContactProperties properties) {
        this.mongo = mongo;
        this.retention = properties.retention();
    }

    @Override
    public void afterPropertiesSet() {
        IndexOperations indexes = mongo.indexOps(ContactRequestDocument.COLLECTION);
        Optional<Duration> existingTtl = indexes.getIndexInfo().stream()
                .filter(info -> TTL_INDEX.equals(info.getName()))
                .findFirst()
                .flatMap(IndexInfo::getExpireAfter);
        if (existingTtl.isPresent() && !existingTtl.get().equals(retention)) {
            throw new IllegalStateException("contact_requests." + TTL_INDEX + " expires after "
                    + existingTtl.get().toSeconds() + " s but CONTACT_RETENTION_DAYS needs "
                    + retention.toSeconds() + " s. Align them (collMod) before starting the contact service.");
        }
        indexes.createIndex(new Index().on("createdAt", Sort.Direction.ASC).named(TTL_INDEX).expire(retention));
        indexes.createIndex(new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
                .named(INBOX_INDEX));
        log.info("contact_request.indexes_ready ttl_days={}", retention.toDays());
    }
}
