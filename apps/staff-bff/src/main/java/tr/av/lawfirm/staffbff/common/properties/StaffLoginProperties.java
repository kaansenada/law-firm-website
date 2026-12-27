package tr.av.lawfirm.staffbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.websupport.RateLimitSpec;

// WHY: checked by a method, not a field annotation, because a secret pasted into the wrong variable must not be printed.
@Validated
@ConfigurationProperties(prefix = "staff.login")
public record StaffLoginProperties(String rateLimit) {

    @AssertTrue(message = "STAFF_LOGIN_RATE_LIMIT must look like 5/10m")
    public boolean isRateLimitValid() {
        return rateLimit != null && rateLimit.matches(RateLimitSpec.PATTERN);
    }

    public RateLimitSpec rateLimitSpec() {
        return RateLimitSpec.parse(rateLimit);
    }

    @Override
    public String toString() {
        return "StaffLoginProperties[rateLimit=***]";
    }
}
