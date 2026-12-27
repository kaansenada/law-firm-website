package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.publicbff.common.Texts;

@Validated
@ConfigurationProperties(prefix = "bff.contact")
public record ContactProperties(
        @Min(1) @Max(3650) int retentionDays,
        @NotBlank @Pattern(regexp = RateLimitSpec.PATTERN) String rateLimit,
        @Email String notifyTo,
        @Email String mailFrom,
        @NotNull @DurationMin(seconds = 1) Duration notificationRetryInterval) {

    public Duration retention() {
        return Duration.ofDays(retentionDays);
    }

    public RateLimitSpec rateLimitSpec() {
        return RateLimitSpec.parse(rateLimit);
    }

    public boolean notificationEnabled() {
        return Texts.hasText(notifyTo) && Texts.hasText(mailFrom);
    }

    @AssertTrue(message = "mailFrom (MAIL_FROM) is required when notifyTo (CONTACT_NOTIFY_TO) is set")
    public boolean isMailFromSetWhenNotifying() {
        return !Texts.hasText(notifyTo) || Texts.hasText(mailFrom);
    }
}
