package tr.av.lawfirm.bff.contact;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ContactRequestRepository extends MongoRepository<ContactRequestDocument, String> {
}
