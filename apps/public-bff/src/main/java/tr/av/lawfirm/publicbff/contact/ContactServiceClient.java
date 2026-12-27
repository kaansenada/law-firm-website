package tr.av.lawfirm.publicbff.contact;

import java.net.http.HttpRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.publicbff.common.properties.ContactServiceProperties;
import tr.av.lawfirm.websupport.ContactServiceConnection;

@Component
@EnableConfigurationProperties(ContactServiceProperties.class)
public class ContactServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ContactServiceClient.class);

    private final ContactServiceConnection connection;
    private final JsonMapper json;

    public ContactServiceClient(ContactServiceProperties properties, JsonMapper json) {
        this.connection = new ContactServiceConnection(properties.url(), properties.token());
        this.json = json;
    }

    public void submit(ContactRequest request) {
        HttpRequest call = connection.request("/contact-requests")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(Submission.from(request))))
                .build();
        int status = statusOf(call);
        if (status == HttpStatus.CREATED.value()) {
            return;
        }
        if (status == HttpStatus.CONFLICT.value()) {
            throw new NoticeVersionMismatchException();
        }
        log.warn("contact_request.forward_failed status={}", status);
        throw new ContactNotForwardedException();
    }

    private int statusOf(HttpRequest call) {
        try {
            return connection.statusOf(call, type -> log.warn("contact_request.response_close_failed type={}", type));
        } catch (ContactServiceConnection.Failed ex) {
            log.warn("contact_request.forward_failed type={}", ex.type());
            throw new ContactNotForwardedException();
        }
    }

    record Submission(String fullName, String email, String phone, String message, Boolean privacyNoticeRead,
            String privacyNoticeVersion) {

        static Submission from(ContactRequest request) {
            return new Submission(request.fullName(), request.email(), request.phone(), request.message(),
                    request.privacyNoticeRead(), request.privacyNoticeVersion());
        }

        // WHY: personal data must never reach a log line, even by accident.
        @Override
        public String toString() {
            return "Submission[privacyNoticeVersion=" + privacyNoticeVersion + "]";
        }
    }
}
