package tr.av.lawfirm.bff.privacy;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface PrivacyNoticeRepository extends MongoRepository<PrivacyNoticeDocument, String> {

    boolean existsByIdAndActiveTrue(String id);
}
