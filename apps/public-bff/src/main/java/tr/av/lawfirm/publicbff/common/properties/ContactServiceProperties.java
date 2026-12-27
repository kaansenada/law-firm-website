package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.websupport.ContactServiceConnection;
import tr.av.lawfirm.websupport.ServiceTokens;

@Validated
@ConfigurationProperties(prefix = "bff.contact-service")
public record ContactServiceProperties(
        @NotBlank @Pattern(regexp = ContactServiceConnection.URL_PATTERN,
                message = ContactServiceConnection.URL_MESSAGE) String url,
        String token) {

    // WHY: a method, not a field annotation, because a failed field annotation prints the rejected value.
    @AssertTrue(message = "CONTACT_SERVICE_PUBLIC_TOKEN needs at least 32 printable ASCII characters without spaces")
    public boolean isTokenStrong() {
        return ServiceTokens.isStrong(token);
    }

    // WHY: a token must never reach a log line.
    @Override
    public String toString() {
        return "ContactServiceProperties[url=" + url + ", token=***]";
    }
}
