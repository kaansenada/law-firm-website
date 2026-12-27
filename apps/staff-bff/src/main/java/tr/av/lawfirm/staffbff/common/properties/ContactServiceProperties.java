package tr.av.lawfirm.staffbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.websupport.ContactServiceConnection;
import tr.av.lawfirm.websupport.ServiceTokens;

// WHY: checked by methods, not field annotations, because a token pasted into the wrong variable must not be printed.
@Validated
@ConfigurationProperties(prefix = "staff.contact-service")
public record ContactServiceProperties(String url, String token) {

    @AssertTrue(message = ContactServiceConnection.URL_MESSAGE)
    public boolean isUrlValid() {
        return url != null && url.matches(ContactServiceConnection.URL_PATTERN);
    }

    @AssertTrue(message = "CONTACT_SERVICE_STAFF_TOKEN needs at least 32 printable ASCII characters without spaces")
    public boolean isTokenStrong() {
        return ServiceTokens.isStrong(token);
    }

    // WHY: a token must never reach a log line.
    @Override
    public String toString() {
        return "ContactServiceProperties[url=***, token=***]";
    }
}
