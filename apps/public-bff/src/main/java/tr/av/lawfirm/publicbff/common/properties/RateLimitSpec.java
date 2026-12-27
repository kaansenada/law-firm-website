package tr.av.lawfirm.publicbff.common.properties;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;

public record RateLimitSpec(int capacity, Duration period) {

    public static final String PATTERN = "^\\s*([1-9]\\d{0,5})\\s*/\\s*([1-9]\\d{0,5})\\s*([sSmMhHdD])\\s*$";

    private static final java.util.regex.Pattern COMPILED = java.util.regex.Pattern.compile(PATTERN);

    public RateLimitSpec {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (period == null || !period.isPositive()) {
            throw new IllegalArgumentException("period must be positive");
        }
    }

    public static RateLimitSpec parse(String value) {
        Matcher m = COMPILED.matcher(value == null ? "" : value);
        if (!m.matches()) {
            throw new IllegalArgumentException("rate limit must look like 5/10m");
        }
        int capacity = Integer.parseInt(m.group(1));
        long amount = Long.parseLong(m.group(2));
        // WHY: Locale.ROOT, because this is a configuration token and tr_TR would break the lookup.
        Duration period = switch (m.group(3).toLowerCase(Locale.ROOT)) {
            case "s" -> Duration.ofSeconds(amount);
            case "m" -> Duration.ofMinutes(amount);
            case "h" -> Duration.ofHours(amount);
            case "d" -> Duration.ofDays(amount);
            default -> throw new IllegalArgumentException("unknown unit");
        };
        return new RateLimitSpec(capacity, period);
    }
}
