package tr.av.lawfirm.contactservice.privacy;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface PrivacyNoticeRepository extends MongoRepository<PrivacyNoticeDocument, String> {

    boolean existsByIdAndActiveTrue(String id);
}
