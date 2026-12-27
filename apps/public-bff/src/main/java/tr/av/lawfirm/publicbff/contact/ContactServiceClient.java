package tr.av.lawfirm.publicbff.contact;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.publicbff.common.properties.ContactServiceProperties;
import tr.av.lawfirm.websupport.ExceptionTypes;

// WHY: nothing here retries: after any failure the request may already be stored, and a repeat would store it twice.
@Component
@EnableConfigurationProperties(ContactServiceProperties.class)
public class ContactServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ContactServiceClient.class);

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);
    // WHY: below the 15 s the site waits, so the visitor still gets the error message.
    static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    // WHY: the JDK client, because HttpURLConnection silently repeats a failed POST.
    final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(CONNECT_TIMEOUT)
            // WHY: an internal call, so the token and the message must not pass through a proxy.
            .proxy(HttpClient.Builder.NO_PROXY)
            .build();

    private final URI target;
    private final String authorization;
    private final JsonMapper json;

    public ContactServiceClient(ContactServiceProperties properties, JsonMapper json) {
        this.target = URI.create(properties.url() + "/contact-requests");
        this.authorization = "Bearer " + properties.token();
        this.json = json;
    }

    public void submit(ContactRequest request) {
        HttpRequest call = HttpRequest.newBuilder(target)
                .timeout(READ_TIMEOUT)
                .header(HttpHeaders.AUTHORIZATION, authorization)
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

    // WHY: the status alone says whether the request was stored; reading the body could turn a stored one into a failure.
    private int statusOf(HttpRequest call) {
        try {
            HttpResponse<InputStream> response = http.send(call, HttpResponse.BodyHandlers.ofInputStream());
            discard(response.body());
            return response.statusCode();
        } catch (IOException ex) {
            log.warn("contact_request.forward_failed type={}", ExceptionTypes.chain(ex));
            throw new ContactNotForwardedException();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("contact_request.forward_failed type={}", ExceptionTypes.chain(ex));
            throw new ContactNotForwardedException();
        }
    }

    private static void discard(InputStream body) {
        try {
            body.close();
        } catch (IOException ex) {
            // WHY: the status has already arrived, so this cannot change the outcome.
            log.warn("contact_request.response_close_failed type={}", ExceptionTypes.chain(ex));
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
