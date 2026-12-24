package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import io.github.bucket4j.TimeMeter;
import java.time.Duration;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import tr.av.lawfirm.bff.common.properties.RateLimitSpec;

class ContactRateLimiterTest {

    static final class ManualTime implements TimeMeter, Ticker {
        final AtomicLong nanos = new AtomicLong();

        @Override public long currentTimeNanos() { return nanos.get(); }
        @Override public boolean isWallClockBased() { return false; }
        @Override public long read() { return nanos.get(); }
        void advance(Duration d) { nanos.addAndGet(d.toNanos()); }
    }

    private final ManualTime time = new ManualTime();
    private final ContactRateLimiter limiter =
            new ContactRateLimiter(RateLimitSpec.parse("5/10m"), time, time);

    @Test
    void allowsABurstOfFiveThenAsksToRetryAfterTwoMinutes() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire("10.0.0.1")).as("request %d", i + 1).isEmpty();
        }
        assertThat(limiter.tryAcquire("10.0.0.1")).isEqualTo(OptionalLong.of(120));

        time.advance(Duration.ofSeconds(119));
        assertThat(limiter.tryAcquire("10.0.0.1")).isEqualTo(OptionalLong.of(1));

        time.advance(Duration.ofSeconds(1));
        assertThat(limiter.tryAcquire("10.0.0.1")).isEmpty();
        assertThat(limiter.tryAcquire("10.0.0.1")).isPresent();
    }

    @Test
    void clientsAreLimitedIndependently() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire("10.0.0.1");
        }
        assertThat(limiter.tryAcquire("10.0.0.1")).isPresent();
        assertThat(limiter.tryAcquire("10.0.0.2")).isEmpty();
    }

    @Test
    void aFullPeriodRestoresTheWholeBurst() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire("10.0.0.1");
        }
        time.advance(Duration.ofMinutes(10));
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire("10.0.0.1")).isEmpty();
        }
    }

    @Test
    void retryAfterIsAlwaysAtLeastOneSecond() {
        ContactRateLimiter fast = new ContactRateLimiter(RateLimitSpec.parse("1/1s"), time, time);
        fast.tryAcquire("k");
        time.advance(Duration.ofMillis(999));
        assertThat(fast.tryAcquire("k")).isEqualTo(OptionalLong.of(1));
    }
}
