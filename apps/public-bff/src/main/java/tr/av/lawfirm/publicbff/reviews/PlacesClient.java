package tr.av.lawfirm.publicbff.reviews;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tr.av.lawfirm.publicbff.common.properties.GooglePlacesProperties;

// WHY: the field mask decides the price tier, so it lists only what PlacesMapper needs.
@Component
public class PlacesClient {

    static final String DEFAULT_BASE_URL = "https://places.googleapis.com";
    static final String FIELD_MASK = "rating,userRatingCount,googleMapsUri,reviews";

    private final GooglePlacesProperties properties;
    private final RestClient restClient;

    @Autowired
    public PlacesClient(GooglePlacesProperties properties) {
        this(properties, DEFAULT_BASE_URL);
    }

    PlacesClient(GooglePlacesProperties properties, String baseUrl) {
        this.properties = properties;
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.timeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.timeout());
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    PlaceDetails fetchPlaceDetails() {
        if (!properties.hasKeyAndPlaceId()) {
            throw new IllegalStateException("Places API key or place ID is not configured");
        }
        try {
            PlaceDetails details = restClient.get()
                    .uri("/v1/places/{placeId}?languageCode={language}", properties.placeId(), properties.language())
                    .header("X-Goog-Api-Key", properties.apiKey())
                    .header("X-Goog-FieldMask", FIELD_MASK)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(PlaceDetails.class);
            if (details == null) {
                throw new PlacesFetchException(PlacesFetchException.Reason.INVALID_RESPONSE, null);
            }
            return details;
        } catch (RestClientResponseException e) {
            throw new PlacesFetchException(PlacesFetchException.Reason.HTTP_ERROR, e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new PlacesFetchException(classify(e), null);
        }
    }

    private static PlacesFetchException.Reason classify(Throwable e) {
        boolean io = false;
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof HttpTimeoutException || t instanceof SocketTimeoutException) {
                return PlacesFetchException.Reason.TIMEOUT;
            }
            if (t instanceof IOException) {
                io = true;
            }
        }
        return io ? PlacesFetchException.Reason.IO_ERROR : PlacesFetchException.Reason.INVALID_RESPONSE;
    }
}
