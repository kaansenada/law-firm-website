package tr.av.lawfirm.publicbff.reviews;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.publicbff.common.ExceptionTypes;
import tr.av.lawfirm.publicbff.common.properties.GooglePlacesProperties;

// WHY: failures are cached for at most FAILURE_TTL, so an outage does not send every visit to Google.
@Service
public class ReviewsService {

    private static final Logger log = LoggerFactory.getLogger(ReviewsService.class);

    static final Duration FAILURE_TTL = Duration.ofMinutes(1);
    private static final String KEY = "place";

    private final GooglePlacesProperties properties;
    private final PlacesClient client;
    private final Cache<String, ReviewsResponse> cache;

    @Autowired
    public ReviewsService(GooglePlacesProperties properties, PlacesClient client) {
        this(properties, client, Ticker.systemTicker());
    }

    ReviewsService(GooglePlacesProperties properties, PlacesClient client, Ticker ticker) {
        this.properties = properties;
        this.client = client;
        Duration okTtl = properties.cacheTtl();
        Duration failureTtl = okTtl.compareTo(FAILURE_TTL) < 0 ? okTtl : FAILURE_TTL;
        this.cache = Caffeine.newBuilder()
                .maximumSize(1)
                .ticker(ticker)
                .executor(Runnable::run)
                .expireAfter(Expiry.<String, ReviewsResponse>creating((key, value) ->
                        value.status() == ReviewsResponse.Status.OK ? okTtl : failureTtl))
                .build();

        if (properties.reviewsSampleData()) {
            log.warn("reviews.sample_data REVIEWS_SAMPLE_DATA=true; /api/v1/reviews answers made-up reviews, for a local demo only");
        } else if (!properties.reviewsEnabled()) {
            log.info("reviews.disabled REVIEWS_ENABLED=false; /api/v1/reviews answers UNAVAILABLE without calling Google");
        } else if (!properties.hasKeyAndPlaceId()) {
            log.warn("reviews.not_configured apiKeySet={} placeIdSet={}; answering UNAVAILABLE",
                    properties.apiKey() != null, properties.placeId() != null);
        }
    }

    public ReviewsResponse reviews() {
        if (properties.reviewsSampleData()) {
            return SampleReviews.response();
        }
        if (!properties.reviewsEnabled() || !properties.hasKeyAndPlaceId()) {
            return ReviewsResponse.unavailable();
        }
        return cache.get(KEY, key -> load());
    }

    private ReviewsResponse load() {
        try {
            ReviewsResponse response = PlacesMapper.toResponse(client.fetchPlaceDetails());
            log.info("places.fetch_ok reviews={}", response.reviews().size());
            return response;
        } catch (PlacesFetchException e) {
            log.warn("places.fetch_failed reason={} status={}", e.reason(),
                    e.httpStatus() == null ? "-" : e.httpStatus());
        } catch (RuntimeException e) {
            // WHY: class name only; the message could echo data.
            log.warn("places.fetch_failed reason=UNEXPECTED type={}", ExceptionTypes.chain(e));
        }
        return ReviewsResponse.unavailable();
    }

    void evictCache() {
        cache.invalidateAll();
    }
}
