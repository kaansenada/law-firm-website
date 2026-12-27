package tr.av.lawfirm.publicbff.privacy;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface PrivacyNoticeRepository extends MongoRepository<PrivacyNoticeDocument, String> {

    boolean existsByIdAndActiveTrue(String id);
}
