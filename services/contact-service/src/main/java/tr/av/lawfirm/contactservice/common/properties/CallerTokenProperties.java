package tr.av.lawfirm.contactservice.common.properties;

import jakarta.validation.constraints.AssertTrue;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

// WHY: checked by methods, not field annotations, because a failed field annotation prints the rejected value.
@Validated
@ConfigurationProperties(prefix = "callers")
public record CallerTokenProperties(String publicToken, String staffToken) {

    private static final Pattern STRONG = Pattern.compile("[\\x21-\\x7E]{32,}");

    @AssertTrue(message = "CONTACT_SERVICE_PUBLIC_TOKEN needs at least 32 printable ASCII characters without spaces")
    public boolean isPublicTokenStrong() {
        return publicToken != null && STRONG.matcher(publicToken).matches();
    }

    @AssertTrue(message = "CONTACT_SERVICE_STAFF_TOKEN needs at least 32 printable ASCII characters without spaces")
    public boolean isStaffTokenStrong() {
        return staffToken != null && STRONG.matcher(staffToken).matches();
    }

    @AssertTrue(message = "CONTACT_SERVICE_PUBLIC_TOKEN and CONTACT_SERVICE_STAFF_TOKEN must differ")
    public boolean isTokensDifferent() {
        return !isPublicTokenStrong() || !publicToken.equals(staffToken);
    }

    // WHY: a token must never reach a log line.
    @Override
    public String toString() {
        return "CallerTokenProperties[publicToken=***, staffToken=***]";
    }
}
