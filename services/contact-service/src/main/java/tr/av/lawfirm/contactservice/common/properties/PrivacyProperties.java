package tr.av.lawfirm.contactservice.common.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "privacy")
public record PrivacyProperties(
        @NotBlank @Pattern(regexp = "^\\d{4}-\\d{2}$") String currentNoticeVersion) {
}
