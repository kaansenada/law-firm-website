package tr.av.lawfirm.publicbff.contact;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import tr.av.lawfirm.publicbff.common.properties.RateLimitSpec;

// WHY: counters are per instance, so with several BFF replicas the effective limit is multiplied.
public class ContactRateLimiter {

    static final long MAX_TRACKED_CLIENTS = 100_000;

    private final RateLimitSpec spec;
    private final TimeMeter timeMeter;
    private final Cache<String, Bucket> buckets;

    public ContactRateLimiter(RateLimitSpec spec) {
        this(spec, TimeMeter.SYSTEM_MILLISECONDS, Ticker.systemTicker());
    }

    ContactRateLimiter(RateLimitSpec spec, TimeMeter timeMeter, Ticker ticker) {
        this.spec = spec;
        this.timeMeter = timeMeter;
        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAX_TRACKED_CLIENTS)
                .expireAfterAccess(spec.period())
                .ticker(ticker)
                .build();
    }

    public OptionalLong tryAcquire(String clientKey) {
        Bucket bucket = buckets.get(clientKey == null ? "" : clientKey, key -> newBucket());
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return OptionalLong.empty();
        }
        long nanos = probe.getNanosToWaitForRefill();
        long seconds = Math.max(1, (nanos + TimeUnit.SECONDS.toNanos(1) - 1) / TimeUnit.SECONDS.toNanos(1));
        return OptionalLong.of(seconds);
    }

    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(spec.capacity()).refillGreedy(spec.capacity(), spec.period()))
                .withCustomTimePrecision(timeMeter)
                .build();
    }
}
