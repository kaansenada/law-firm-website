package tr.av.lawfirm.publicbff.reviews;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import tr.av.lawfirm.publicbff.common.Texts;

final class PlacesMapper {

    static final int MAX_REVIEWS = 5;

    private PlacesMapper() {
    }

    static ReviewsResponse toResponse(PlaceDetails details) {
        List<Review> reviews = details.reviews() == null ? List.of()
                : details.reviews().stream()
                        .filter(Objects::nonNull)
                        .map(PlacesMapper::toReview)
                        .filter(Objects::nonNull)
                        .limit(MAX_REVIEWS)
                        .toList();
        Integer totalCount = details.userRatingCount() != null && details.userRatingCount() >= 0
                ? details.userRatingCount() : null;
        return new ReviewsResponse(
                ReviewsResponse.Status.OK,
                averageRating(details.rating()),
                totalCount,
                httpUrlOrNull(details.googleMapsUri()),
                reviews);
    }

    // WHY: a review without its author cannot carry the attribution Google requires, so it is dropped.
    static Review toReview(PlaceDetails.GoogleReview google) {
        String text = textOf(google.text());
        if (text == null) {
            text = textOf(google.originalText());
        }
        PlaceDetails.AuthorAttribution author = google.authorAttribution();
        String authorName = author == null ? null : Texts.stripToNull(author.displayName());
        String relativeTime = Texts.stripToNull(google.relativePublishTimeDescription());
        Integer rating = reviewRating(google.rating());
        if (text == null || authorName == null || relativeTime == null || rating == null) {
            return null;
        }
        return new Review(
                authorName,
                httpUrlOrNull(author.uri()),
                httpUrlOrNull(author.photoUri()),
                rating,
                relativeTime,
                instantOrNull(google.publishTime()),
                text);
    }

    private static String textOf(PlaceDetails.LocalizedText localized) {
        return localized == null ? null : Texts.stripToNull(localized.text());
    }

    private static Integer reviewRating(Double rating) {
        if (rating == null || rating.isNaN()) {
            return null;
        }
        long rounded = Math.round(rating);
        return rounded >= 1 && rounded <= 5 ? (int) rounded : null;
    }

    private static Double averageRating(Double rating) {
        return rating != null && rating >= 1.0 && rating <= 5.0 ? rating : null;
    }

    static String httpUrlOrNull(String value) {
        String url = Texts.stripToNull(value);
        if (url == null) {
            return null;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("https") || scheme.equals("http")) && uri.getHost() != null ? url : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    static String instantOrNull(String value) {
        String time = Texts.stripToNull(value);
        if (time == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(time).toInstant().toString();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
