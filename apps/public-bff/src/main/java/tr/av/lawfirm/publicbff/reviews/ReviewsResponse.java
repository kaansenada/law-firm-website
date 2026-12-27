package tr.av.lawfirm.publicbff.reviews;

import java.util.List;

// WHY: UNAVAILABLE does not expose the reason, because the frontend hides the section in every case.
public record ReviewsResponse(
        Status status,
        Double averageRating,
        Integer totalCount,
        String googleMapsUri,
        List<Review> reviews) {

    public enum Status { OK, UNAVAILABLE }

    private static final ReviewsResponse UNAVAILABLE =
            new ReviewsResponse(Status.UNAVAILABLE, null, null, null, List.of());

    public ReviewsResponse {
        reviews = List.copyOf(reviews);
    }

    public static ReviewsResponse unavailable() {
        return UNAVAILABLE;
    }
}
