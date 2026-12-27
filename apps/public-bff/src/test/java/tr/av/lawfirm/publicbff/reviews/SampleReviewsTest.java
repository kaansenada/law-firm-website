package tr.av.lawfirm.publicbff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

class SampleReviewsTest {

    private final ReviewsResponse response = SampleReviews.response();
    private final List<Review> reviews = response.reviews();

    @Test
    void everySampleIsRecognizableAndLinksToNoRealPersonOrPlace() {
        assertThat(response.googleMapsUri()).isNull();
        assertThat(reviews).allSatisfy(review -> {
            assertThat(review.authorName()).startsWith("Örnek");
            assertThat(review.text()).startsWith("Örnek");
            assertThat(review.authorUri()).isNull();
            assertThat(review.profilePhotoUrl()).isNull();
        });
    }

    @Test
    void summaryMatchesTheListedSamples() {
        assertThat(response.totalCount()).isEqualTo(reviews.size());
        assertThat(response.averageRating())
                .isCloseTo(reviews.stream().mapToInt(Review::rating).average().orElseThrow(), within(0.05));
    }

    @Test
    void samplesShowDifferentRatingsAndOneLongText() {
        assertThat(reviews.stream().map(Review::rating).distinct().count()).isGreaterThan(1);
        assertThat(reviews.stream().filter(review -> review.text().length() > 200)).hasSize(1);
    }
}
