package tr.av.lawfirm.contactservice.privacy;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "privacy_notices")
public record PrivacyNoticeDocument(
        @Id String id,
        Instant publishedAt,
        String url,
        String contentSha256,
        boolean active) {
}
