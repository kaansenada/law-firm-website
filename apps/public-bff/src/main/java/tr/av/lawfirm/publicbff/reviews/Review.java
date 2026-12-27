package tr.av.lawfirm.publicbff.reviews;

public record Review(
        String authorName,
        String authorUri,
        String profilePhotoUrl,
        int rating,
        String relativeTime,
        String publishTime,
        String text) {
}
