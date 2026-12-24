package tr.av.lawfirm.bff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static tr.av.lawfirm.bff.reviews.ReviewsFixtures.details;
import static tr.av.lawfirm.bff.reviews.ReviewsFixtures.review;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlacesMapperTest {

    @Test
    void mapsEveryFieldOfTheContract() {
        ReviewsResponse response = PlacesMapper.toResponse(details(1));

        assertThat(response.status()).isEqualTo(ReviewsResponse.Status.OK);
        assertThat(response.averageRating()).isEqualTo(4.8);
        assertThat(response.totalCount()).isEqualTo(23);
        assertThat(response.googleMapsUri()).isEqualTo(ReviewsFixtures.MAPS_URI);
        assertThat(response.reviews()).containsExactly(new Review(
                "Örnek Kişi 1",
                "https://www.google.com/maps/contrib/100000000000000000001/reviews",
                "https://lh3.googleusercontent.com/a/example1=s128",
                5,
                "1 ay önce",
                "2026-10-11T09:30:00.123456789Z",
                "Örnek yorum metni 1"));
    }

    @Test
    void moreThanFiveReviewsAreTrimmedInGooglesOrder() {
        List<Review> reviews = PlacesMapper.toResponse(details(7)).reviews();

        assertThat(reviews).hasSize(5);
        assertThat(reviews).extracting(Review::authorName)
                .containsExactly("Örnek Kişi 1", "Örnek Kişi 2", "Örnek Kişi 3", "Örnek Kişi 4", "Örnek Kişi 5");
    }

    @Test
    void textFallsBackToOriginalText() {
        PlaceDetails.GoogleReview r = review(1);
        PlaceDetails.GoogleReview noTranslation = new PlaceDetails.GoogleReview(r.rating(),
                r.relativePublishTimeDescription(), null, r.originalText(), r.authorAttribution(), r.publishTime());

        assertThat(PlacesMapper.toReview(noTranslation).text()).isEqualTo("Original sample text 1");
    }

    @Test
    void reviewsThatCannotBeShownAreDroppedBeforeTrimming() {
        PlaceDetails.GoogleReview r = review(9);
        List<PlaceDetails.GoogleReview> input = new ArrayList<>();
        input.add(new PlaceDetails.GoogleReview(r.rating(), r.relativePublishTimeDescription(),
                new PlaceDetails.LocalizedText("  ", "tr"), null, r.authorAttribution(), r.publishTime()));
        input.add(new PlaceDetails.GoogleReview(r.rating(), r.relativePublishTimeDescription(), r.text(),
                null, null, r.publishTime()));
        input.add(new PlaceDetails.GoogleReview(r.rating(), " ", r.text(), null, r.authorAttribution(), r.publishTime()));
        input.add(new PlaceDetails.GoogleReview(0.0, r.relativePublishTimeDescription(), r.text(), null,
                r.authorAttribution(), r.publishTime()));
        input.add(new PlaceDetails.GoogleReview(null, r.relativePublishTimeDescription(), r.text(), null,
                r.authorAttribution(), r.publishTime()));
        input.add(null);
        for (int n = 1; n <= 6; n++) {
            input.add(review(n));
        }

        List<Review> reviews = PlacesMapper.toResponse(new PlaceDetails(4.8, 23, null, input)).reviews();

        assertThat(reviews).extracting(Review::authorName)
                .containsExactly("Örnek Kişi 1", "Örnek Kişi 2", "Örnek Kişi 3", "Örnek Kişi 4", "Örnek Kişi 5");
    }

    @Test
    void invalidOrMissingOptionalValuesBecomeNull() {
        PlaceDetails.GoogleReview r = review(1);
        PlaceDetails.GoogleReview odd = new PlaceDetails.GoogleReview(4.0, r.relativePublishTimeDescription(),
                r.text(), null, new PlaceDetails.AuthorAttribution("Örnek Kişi", "javascript:alert(1)", "not a url"),
                "dün");

        Review review = PlacesMapper.toReview(odd);
        assertThat(review.authorUri()).isNull();
        assertThat(review.profilePhotoUrl()).isNull();
        assertThat(review.publishTime()).isNull();
        assertThat(review.rating()).isEqualTo(4);

        ReviewsResponse noRatings = PlacesMapper.toResponse(new PlaceDetails(0.0, null, "ftp://example.com", null));
        assertThat(noRatings.status()).isEqualTo(ReviewsResponse.Status.OK);
        assertThat(noRatings.averageRating()).isNull();
        assertThat(noRatings.totalCount()).isNull();
        assertThat(noRatings.googleMapsUri()).isNull();
        assertThat(noRatings.reviews()).isEmpty();
    }

    @Test
    void upperCaseSchemesAndOffsetsAreNormalized() {
        assertThat(PlacesMapper.httpUrlOrNull("HTTPS://maps.google.com/?cid=1")).isEqualTo("HTTPS://maps.google.com/?cid=1");
        assertThat(PlacesMapper.instantOrNull("2026-10-12T12:30:00+03:00")).isEqualTo("2026-10-12T09:30:00Z");
    }
}
