package tr.av.lawfirm.bff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static tr.av.lawfirm.bff.reviews.ReviewsFixtures.details;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tr.av.lawfirm.bff.common.properties.GooglePlacesProperties;

@ExtendWith(OutputCaptureExtension.class)
class ReviewsServiceTest {

    static final class FakeTicker implements Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(Duration duration) {
            nanos.addAndGet(duration.toNanos());
        }
    }

    private final PlacesClient client = mock(PlacesClient.class);
    private final FakeTicker ticker = new FakeTicker();

    private ReviewsService service(GooglePlacesProperties properties) {
        return new ReviewsService(properties, client, ticker);
    }

    @Test
    void flagOffAnswersUnavailableWithoutCallingGoogle(CapturedOutput output) {
        ReviewsResponse response = service(ReviewsFixtures.properties(false, ReviewsFixtures.API_KEY,
                ReviewsFixtures.PLACE_ID)).reviews();

        assertThat(response).isEqualTo(ReviewsResponse.unavailable());
        assertThat(response.reviews()).isEmpty();
        assertThat(response.averageRating()).isNull();
        verifyNoInteractions(client);
        assertThat(output).contains("reviews.disabled");
    }

    @Test
    void missingKeyOrPlaceIdAnswersUnavailableWithoutCallingGoogle(CapturedOutput output) {
        assertThat(service(ReviewsFixtures.properties(true, null, ReviewsFixtures.PLACE_ID)).reviews())
                .isEqualTo(ReviewsResponse.unavailable());
        assertThat(service(ReviewsFixtures.properties(true, ReviewsFixtures.API_KEY, "  ")).reviews())
                .isEqualTo(ReviewsResponse.unavailable());
        verifyNoInteractions(client);
        assertThat(output).contains("reviews.not_configured").doesNotContain(ReviewsFixtures.API_KEY);
    }

    @Test
    void happyPathMapsAndCachesForTheConfiguredTtl() {
        when(client.fetchPlaceDetails()).thenReturn(details(2));
        ReviewsService service = service(ReviewsFixtures.enabled());

        ReviewsResponse first = service.reviews();
        ticker.advance(Duration.ofMinutes(29));
        ReviewsResponse second = service.reviews();

        assertThat(first.status()).isEqualTo(ReviewsResponse.Status.OK);
        assertThat(first.reviews()).hasSize(2);
        assertThat(second).isSameAs(first);
        verify(client, times(1)).fetchPlaceDetails();

        ticker.advance(Duration.ofMinutes(2));
        service.reviews();
        verify(client, times(2)).fetchPlaceDetails();
    }

    @Test
    void moreThanFiveReviewsAreTrimmed() {
        when(client.fetchPlaceDetails()).thenReturn(details(8));

        assertThat(service(ReviewsFixtures.enabled()).reviews().reviews()).hasSize(5);
    }

    @Test
    void googleHttpErrorAnswersUnavailableAndLogsOnlyTheReason(CapturedOutput output) {
        when(client.fetchPlaceDetails())
                .thenThrow(new PlacesFetchException(PlacesFetchException.Reason.HTTP_ERROR, 503));

        assertThat(service(ReviewsFixtures.enabled()).reviews()).isEqualTo(ReviewsResponse.unavailable());
        assertThat(output).contains("places.fetch_failed reason=HTTP_ERROR status=503");
    }

    @Test
    void timeoutAnswersUnavailable(CapturedOutput output) {
        when(client.fetchPlaceDetails())
                .thenThrow(new PlacesFetchException(PlacesFetchException.Reason.TIMEOUT, null));

        assertThat(service(ReviewsFixtures.enabled()).reviews()).isEqualTo(ReviewsResponse.unavailable());
        assertThat(output).contains("places.fetch_failed reason=TIMEOUT status=-");
    }

    @Test
    void unexpectedErrorAnswersUnavailableWithoutItsMessage(CapturedOutput output) {
        when(client.fetchPlaceDetails()).thenThrow(new IllegalStateException("Örnek Kişi wrote something"));

        assertThat(service(ReviewsFixtures.enabled()).reviews()).isEqualTo(ReviewsResponse.unavailable());
        assertThat(output).contains("places.fetch_failed reason=UNEXPECTED type=IllegalStateException")
                .doesNotContain("Örnek Kişi");
    }

    @Test
    void failuresAreCachedBrieflySoAnOutageDoesNotHammerGoogle() {
        when(client.fetchPlaceDetails())
                .thenThrow(new PlacesFetchException(PlacesFetchException.Reason.TIMEOUT, null))
                .thenReturn(details(1));
        ReviewsService service = service(ReviewsFixtures.enabled());

        assertThat(service.reviews().status()).isEqualTo(ReviewsResponse.Status.UNAVAILABLE);
        assertThat(service.reviews().status()).isEqualTo(ReviewsResponse.Status.UNAVAILABLE);
        verify(client, times(1)).fetchPlaceDetails();

        ticker.advance(ReviewsService.FAILURE_TTL.plusSeconds(1));
        assertThat(service.reviews().status()).isEqualTo(ReviewsResponse.Status.OK);
        verify(client, times(2)).fetchPlaceDetails();
    }

    @Test
    void logsNeverContainReviewTextOrAuthorNames(CapturedOutput output) {
        PlaceDetails details = details(3);
        when(client.fetchPlaceDetails()).thenReturn(details);

        service(ReviewsFixtures.enabled()).reviews();

        assertThat(output).contains("places.fetch_ok reviews=3");
        for (String sensitive : ReviewsFixtures.sensitiveStrings(details)) {
            assertThat(output).doesNotContain(sensitive);
        }
        assertThat(output).doesNotContain(ReviewsFixtures.API_KEY);
    }
}
