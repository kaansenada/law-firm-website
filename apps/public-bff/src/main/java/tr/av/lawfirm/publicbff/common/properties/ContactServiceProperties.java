package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "bff.contact-service")
public record ContactServiceProperties(
        @NotBlank @Pattern(regexp = "^https?://[A-Za-z0-9.\\-]+(:\\d{1,5})?$",
                message = "CONTACT_SERVICE_URL must look like http://contact-service:8082") String url,
        String token) {

    private static final java.util.regex.Pattern STRONG = java.util.regex.Pattern.compile("[\\x21-\\x7E]{32,}");

    // WHY: a method, not a field annotation, because a failed field annotation prints the rejected value.
    @AssertTrue(message = "CONTACT_SERVICE_PUBLIC_TOKEN needs at least 32 printable ASCII characters without spaces")
    public boolean isTokenStrong() {
        return token != null && STRONG.matcher(token).matches();
    }

    // WHY: a token must never reach a log line.
    @Override
    public String toString() {
        return "ContactServiceProperties[url=" + url + ", token=***]";
    }
}
