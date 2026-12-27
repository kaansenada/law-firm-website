package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.publicbff.common.Texts;

@Validated
@ConfigurationProperties(prefix = "bff.google.places")
public record GooglePlacesProperties(
        String apiKey,
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]{10,300}$") String placeId,
        @NotBlank @Pattern(regexp = "^[a-z]{2}(-[A-Z]{2})?$") String language,
        @NotNull @DurationUnit(ChronoUnit.MILLIS) Duration timeout,
        boolean reviewsEnabled,
        boolean reviewsSampleData,
        @NotNull Duration cacheTtl) {

    public GooglePlacesProperties {
        apiKey = Texts.stripToNull(apiKey);
        placeId = Texts.stripToNull(placeId);
    }

    public boolean hasKeyAndPlaceId() {
        return Texts.hasText(apiKey) && Texts.hasText(placeId);
    }

    private static final Duration MIN_TIMEOUT = Duration.ofMillis(100);
    private static final Duration MAX_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration MAX_CACHE_TTL = Duration.ofDays(30);

    @AssertTrue(message = "timeout must be between 100 ms and 30 s")
    public boolean isTimeoutInRange() {
        return timeout == null || (timeout.compareTo(MIN_TIMEOUT) >= 0 && timeout.compareTo(MAX_TIMEOUT) <= 0);
    }

    @AssertTrue(message = "cacheTtl must be positive and at most 30 days")
    public boolean isCacheTtlInRange() {
        return cacheTtl == null || (cacheTtl.isPositive() && cacheTtl.compareTo(MAX_CACHE_TTL) <= 0);
    }

    @AssertTrue(message = "apiKey and placeId are required when reviewsEnabled is true")
    public boolean isConfiguredWhenEnabled() {
        return !reviewsEnabled || hasKeyAndPlaceId();
    }

    @AssertTrue(message = "REVIEWS_SAMPLE_DATA and REVIEWS_ENABLED cannot both be true; set one of them to false")
    public boolean isSampleDataSeparateFromRealReviews() {
        return !(reviewsSampleData && reviewsEnabled);
    }

    // WHY: the key must never appear in logs or actuator output.
    @Override
    public String toString() {
        return "GooglePlacesProperties[apiKey=" + (Texts.hasText(apiKey) ? "***" : "<blank>")
                + ", placeId=" + placeId + ", language=" + language + ", timeout=" + timeout
                + ", reviewsEnabled=" + reviewsEnabled
                + ", reviewsSampleData=" + reviewsSampleData + ", cacheTtl=" + cacheTtl + "]";
    }
}
