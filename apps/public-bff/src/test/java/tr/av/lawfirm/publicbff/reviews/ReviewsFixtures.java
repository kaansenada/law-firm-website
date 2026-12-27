package tr.av.lawfirm.publicbff.reviews;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import tr.av.lawfirm.publicbff.common.properties.GooglePlacesProperties;

// WHY: fictional Google data only, never real people or reviews.
final class ReviewsFixtures {

    static final String PLACE_ID = "ChIJexamplePlaceId_123";
    static final String API_KEY = "places-key-must-never-leak";
    static final String MAPS_URI = "https://maps.google.com/?cid=1234567890";
    // WHY: the timeout covers the whole call, so a cold JVM's first request needs headroom to avoid a false TIMEOUT.
    static final Duration GENEROUS_TIMEOUT = Duration.ofSeconds(5);

    private ReviewsFixtures() {
    }

    static GooglePlacesProperties enabled() {
        return properties(true, API_KEY, PLACE_ID);
    }

    static GooglePlacesProperties properties(boolean enabled, String apiKey, String placeId) {
        return withTimeout(enabled, apiKey, placeId, GENEROUS_TIMEOUT);
    }

    static GooglePlacesProperties withTimeout(Duration timeout) {
        return withTimeout(true, API_KEY, PLACE_ID, timeout);
    }

    private static GooglePlacesProperties withTimeout(boolean enabled, String apiKey, String placeId, Duration timeout) {
        return new GooglePlacesProperties(apiKey, placeId, "tr", timeout, enabled, false, Duration.ofMinutes(30));
    }

    static GooglePlacesProperties sampleData() {
        return new GooglePlacesProperties(null, null, "tr", GENEROUS_TIMEOUT, false, true, Duration.ofMinutes(30));
    }

    static PlaceDetails.GoogleReview review(int n) {
        return new PlaceDetails.GoogleReview(
                5.0,
                n + " ay önce",
                new PlaceDetails.LocalizedText("Örnek yorum metni " + n, "tr"),
                new PlaceDetails.LocalizedText("Original sample text " + n, "en"),
                new PlaceDetails.AuthorAttribution("Örnek Kişi " + n,
                        "https://www.google.com/maps/contrib/10000000000000000000" + n + "/reviews",
                        "https://lh3.googleusercontent.com/a/example" + n + "=s128"),
                "2026-10-1" + n + "T09:30:00.123456789Z");
    }

    static PlaceDetails details(int reviewCount) {
        return new PlaceDetails(4.8, 23, MAPS_URI,
                IntStream.rangeClosed(1, reviewCount).mapToObj(ReviewsFixtures::review).toList());
    }

    static List<String> sensitiveStrings(PlaceDetails details) {
        return details.reviews().stream()
                .flatMap(r -> java.util.stream.Stream.of(r.text().text(), r.authorAttribution().displayName()))
                .toList();
    }
}
