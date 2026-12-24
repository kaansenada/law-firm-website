package tr.av.lawfirm.bff.reviews;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlacesClientTest {

    static final String PATH = "/v1/places/" + ReviewsFixtures.PLACE_ID;

    static final String GOOGLE_JSON = """
            {
              "rating": 4.6,
              "userRatingCount": 12,
              "googleMapsUri": "https://maps.google.com/?cid=1234567890",
              "someNewGoogleField": {"ignored": true},
              "reviews": [{
                "name": "places/ChIJexamplePlaceId_123/reviews/abc",
                "relativePublishTimeDescription": "3 hafta önce",
                "rating": 5,
                "text": {"text": "Örnek yorum", "languageCode": "tr"},
                "originalText": {"text": "Örnek yorum", "languageCode": "tr"},
                "authorAttribution": {
                  "displayName": "Örnek Kişi",
                  "uri": "https://www.google.com/maps/contrib/1/reviews",
                  "photoUri": "https://lh3.googleusercontent.com/a/example=s128"
                },
                "publishTime": "2026-11-30T08:00:00.123456Z",
                "flagContentUri": "https://www.google.com/local/review/rap/report"
              }]
            }
            """;

    private WireMockServer server;
    private PlacesClient client;

    @BeforeEach
    void start() {
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        client = new PlacesClient(ReviewsFixtures.enabled(), server.baseUrl());
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    @Test
    void sendsKeyInHeaderTheExactFieldMaskAndTurkishLanguage() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson(GOOGLE_JSON)));

        PlaceDetails details = client.fetchPlaceDetails();

        assertThat(details.rating()).isEqualTo(4.6);
        assertThat(details.userRatingCount()).isEqualTo(12);
        assertThat(details.reviews()).hasSize(1);
        PlaceDetails.GoogleReview review = details.reviews().getFirst();
        assertThat(review.relativePublishTimeDescription()).isEqualTo("3 hafta önce");
        assertThat(review.authorAttribution().displayName()).isEqualTo("Örnek Kişi");
        assertThat(review.text().text()).isEqualTo("Örnek yorum");

        server.verify(getRequestedFor(urlPathEqualTo(PATH))
                .withQueryParam("languageCode", equalTo("tr"))
                .withHeader("X-Goog-Api-Key", equalTo(ReviewsFixtures.API_KEY))
                .withHeader("X-Goog-FieldMask", equalTo("rating,userRatingCount,googleMapsUri,reviews")));
        assertThat(server.getAllServeEvents()).allSatisfy(event ->
                assertThat(event.getRequest().getUrl()).doesNotContain(ReviewsFixtures.API_KEY));
    }

    @Test
    void httpErrorKeepsOnlyTheStatus() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(403)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":{\"message\":\"API key not valid. secret-detail\"}}")));

        PlacesFetchException e = catchThrowableOfType(PlacesFetchException.class, client::fetchPlaceDetails);

        assertThat(e.reason()).isEqualTo(PlacesFetchException.Reason.HTTP_ERROR);
        assertThat(e.httpStatus()).isEqualTo(403);
        assertThat(e.getMessage()).doesNotContain("secret-detail");
        assertThat(e.getCause()).isNull();
    }

    @Test
    void serverErrorIsAnHttpError() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(503)));

        PlacesFetchException e = catchThrowableOfType(PlacesFetchException.class, client::fetchPlaceDetails);

        assertThat(e.reason()).isEqualTo(PlacesFetchException.Reason.HTTP_ERROR);
        assertThat(e.httpStatus()).isEqualTo(503);
    }

    @Test
    void slowAnswerTimesOut() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson(GOOGLE_JSON).withFixedDelay(10_000)));
        PlacesClient impatientClient = new PlacesClient(ReviewsFixtures.withTimeout(Duration.ofMillis(300)), server.baseUrl());

        long start = System.nanoTime();
        PlacesFetchException e = catchThrowableOfType(PlacesFetchException.class, impatientClient::fetchPlaceDetails);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(e.reason()).isEqualTo(PlacesFetchException.Reason.TIMEOUT);
        assertThat(elapsedMs).isLessThan(3_000);
    }

    @Test
    void malformedJsonIsAnInvalidResponse() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson("{\"rating\": ")));

        PlacesFetchException e = catchThrowableOfType(PlacesFetchException.class, client::fetchPlaceDetails);

        assertThat(e.reason()).isEqualTo(PlacesFetchException.Reason.INVALID_RESPONSE);
    }

    @Test
    void droppedConnectionIsAnIoError() {
        server.stubFor(get(urlPathEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        PlacesFetchException e = catchThrowableOfType(PlacesFetchException.class, client::fetchPlaceDetails);

        assertThat(e.reason()).isEqualTo(PlacesFetchException.Reason.IO_ERROR);
    }
}
