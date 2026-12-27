package tr.av.lawfirm.staffbff.message;

import java.net.http.HttpRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.staffbff.common.StaffProblem;
import tr.av.lawfirm.staffbff.common.properties.ContactServiceProperties;
import tr.av.lawfirm.websupport.ContactServiceConnection;
import tr.av.lawfirm.websupport.ExceptionTypes;

// WHY: the id in a path must already be checked, because it goes into the address as it is.
@Component
class ContactServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ContactServiceClient.class);
    private static final String PATH = "/contact-requests";

    private final ContactServiceConnection connection;
    private final JsonMapper json;

    ContactServiceClient(ContactServiceProperties properties, JsonMapper json) {
        this.connection = new ContactServiceConnection(properties.url(), properties.token());
        this.json = json;
    }

    StoredPage list(String status, int page) {
        ContactServiceConnection.Answer answer = read(PATH + "?status=" + status + "&page=" + page);
        return parse(answer, StoredPage.class);
    }

    StoredMessage get(String id) {
        ContactServiceConnection.Answer answer = read(PATH + "/" + id);
        if (answer.status() == HttpStatus.NOT_FOUND.value()) {
            throw StaffProblem.NOT_FOUND.failure();
        }
        return parse(answer, StoredMessage.class);
    }

    void setStatus(String id, StatusChange change) {
        HttpRequest call = connection.request(PATH + "/" + id + "/status")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(change)))
                .build();
        int status = statusOf(call);
        if (status == HttpStatus.NOT_FOUND.value()) {
            throw StaffProblem.NOT_FOUND.failure();
        }
        if (status != HttpStatus.NO_CONTENT.value()) {
            throw unexpected(status);
        }
    }

    private ContactServiceConnection.Answer read(String path) {
        try {
            return connection.read(connection.request(path).build());
        } catch (ContactServiceConnection.Failed ex) {
            throw failed(ex.type());
        }
    }

    private int statusOf(HttpRequest call) {
        try {
            return connection.statusOf(call, type -> log.warn("contact_service.response_close_failed type={}", type));
        } catch (ContactServiceConnection.Failed ex) {
            throw failed(ex.type());
        }
    }

    // WHY: a field the service adds must not break the inbox, but one it leaves out must not be shown as empty.
    private <T> T parse(ContactServiceConnection.Answer answer, Class<T> type) {
        if (answer.status() != HttpStatus.OK.value()) {
            throw unexpected(answer.status());
        }
        try {
            T parsed = json.readerFor(type)
                    .with(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(answer.body());
            if (parsed == null) {
                throw failed("null");
            }
            return parsed;
        } catch (JacksonException ex) {
            // WHY: the types only, because the parser's message quotes the body.
            throw failed(ExceptionTypes.chain(ex));
        }
    }

    private RuntimeException unexpected(int status) {
        log.warn("contact_service.call_failed status={}", status);
        return StaffProblem.UNAVAILABLE.failure();
    }

    private RuntimeException failed(String type) {
        log.warn("contact_service.call_failed type={}", type);
        return StaffProblem.UNAVAILABLE.failure();
    }
}
