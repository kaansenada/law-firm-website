package tr.av.lawfirm.publicbff.reviews;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

// WHY: unknown fields are ignored so Google can add fields without breaking the BFF.
@JsonIgnoreProperties(ignoreUnknown = true)
record PlaceDetails(
        Double rating,
        Integer userRatingCount,
        String googleMapsUri,
        List<GoogleReview> reviews) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GoogleReview(
            Double rating,
            String relativePublishTimeDescription,
            LocalizedText text,
            LocalizedText originalText,
            AuthorAttribution authorAttribution,
            String publishTime) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LocalizedText(String text, String languageCode) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AuthorAttribution(String displayName, String uri, String photoUri) {
    }
}
