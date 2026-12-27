package tr.av.lawfirm.staffbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.websupport.Texts;

// WHY: checked by methods, not field annotations, because a failed field annotation prints the rejected value.
@Validated
@ConfigurationProperties(prefix = "staff.account")
public record StaffAccountProperties(String username, String passwordHash) {

    // WHY: cost 10 to 31, followed by 22 characters of salt and 31 of hash.
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$([12][0-9]|3[01])\\$[./A-Za-z0-9]{53}");

    // WHY: 100 is the contract's limit, so a longer name could never log in.
    @AssertTrue(message = "STAFF_USERNAME must be set, with at most 100 characters")
    public boolean isUsernameValid() {
        return Texts.hasText(username) && username.length() <= 100;
    }

    @AssertTrue(message = "STAFF_PASSWORD_HASH must be a bcrypt hash ($2a$, $2b$ or $2y$) with cost 10 or more")
    public boolean isPasswordHashValid() {
        return passwordHash != null && BCRYPT.matcher(passwordHash).matches();
    }

    // WHY: neither the name nor the hash may reach a log line.
    @Override
    public String toString() {
        return "StaffAccountProperties[username=***, passwordHash=***]";
    }
}
