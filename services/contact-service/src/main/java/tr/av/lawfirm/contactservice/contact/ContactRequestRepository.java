package tr.av.lawfirm.contactservice.contact;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

public interface ContactRequestRepository extends MongoRepository<ContactRequestDocument, String> {

    // WHY: the id alone is always readable, even when a hand-edited document cannot be loaded.
    interface PendingNotification {
        String getId();
    }

    Page<ContactRequestDocument> findByStatus(ContactRequestDocument.Status status, Pageable pageable);

    Optional<PendingNotification> findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(Instant now);

    // WHY: field-only updates never overwrite the firm's status change or recreate a deleted request.
    @Query("{ '_id': ?0 }")
    @Update("{ '$unset': { 'notificationDueAt': '' } }")
    void clearNotification(String id);

    @Query("{ '_id': ?0, 'notificationDueAt': { '$exists': true } }")
    @Update("{ '$set': { 'notificationDueAt': ?1 } }")
    void postponeNotification(String id, Instant dueAt);
}
