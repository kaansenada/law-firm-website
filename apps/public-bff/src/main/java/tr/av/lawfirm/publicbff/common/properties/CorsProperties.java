package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "bff.cors")
public record CorsProperties(
        @NotNull List<@Pattern(regexp = "^https?://[a-z0-9.\\-]+(:\\d{1,5})?$",
                message = "must be an exact origin like https://example.com") String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins.stream()
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .map(origin -> origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin)
                .map(origin -> origin.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }
}
