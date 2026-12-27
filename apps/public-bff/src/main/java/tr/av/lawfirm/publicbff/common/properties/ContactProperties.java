package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.websupport.RateLimitSpec;

@Validated
@ConfigurationProperties(prefix = "bff.contact")
public record ContactProperties(@NotBlank @Pattern(regexp = RateLimitSpec.PATTERN) String rateLimit) {

    public RateLimitSpec rateLimitSpec() {
        return RateLimitSpec.parse(rateLimit);
    }
}
