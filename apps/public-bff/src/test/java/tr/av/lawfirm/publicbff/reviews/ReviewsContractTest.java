package tr.av.lawfirm.publicbff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.publicbff.OpenApiContract;
import tr.av.lawfirm.publicbff.common.properties.GooglePlacesProperties;

@WebMvcTest(ReviewsController.class)
@Import(ReviewsService.class)
@EnableConfigurationProperties(GooglePlacesProperties.class)
@TestPropertySource(properties = {
        "bff.google.places.reviews-enabled=true",
        "bff.google.places.api-key=" + ReviewsFixtures.API_KEY,
        "bff.google.places.place-id=" + ReviewsFixtures.PLACE_ID,
        "bff.google.places.language=tr",
        "bff.google.places.timeout=500",
        "bff.google.places.cache-ttl=PT30M"})
class ReviewsContractTest {

    static final String UNAVAILABLE_JSON =
            "{\"status\":\"UNAVAILABLE\",\"averageRating\":null,\"totalCount\":null,\"googleMapsUri\":null,\"reviews\":[]}";

    @Autowired MockMvc mvc;
    @Autowired ReviewsService service;
    @MockitoBean PlacesClient client;

    @BeforeEach
    void clearCache() {
        service.evictCache();
    }

    @Test
    void okResponseMatchesTheContract() throws Exception {
        when(client.fetchPlaceDetails()).thenReturn(ReviewsFixtures.details(7));

        MockHttpServletResponse response = send();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"status\":\"OK\"", "\"averageRating\":4.8", "\"totalCount\":23",
                        "\"relativeTime\":\"1 ay önce\"", "\"authorUri\":\"https://www.google.com/maps/contrib/")
                .doesNotContain(ReviewsFixtures.API_KEY, "Örnek Kişi 6", "originalText", "authorAttribution");
        OpenApiContract.assertGetMatches(ReviewsController.PATH, response);
    }

    @Test
    void okWithNullOptionalFieldsMatchesTheContract() throws Exception {
        PlaceDetails.GoogleReview r = ReviewsFixtures.review(1);
        when(client.fetchPlaceDetails()).thenReturn(new PlaceDetails(null, null, null, List.of(
                new PlaceDetails.GoogleReview(3.0, r.relativePublishTimeDescription(), r.text(), null,
                        new PlaceDetails.AuthorAttribution("Örnek Kişi", null, null), null))));

        MockHttpServletResponse response = send();

        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"averageRating\":null", "\"authorUri\":null", "\"publishTime\":null");
        OpenApiContract.assertGetMatches(ReviewsController.PATH, response);
    }

    @Test
    void googleFailureIsUnavailableMatchingTheContract() throws Exception {
        when(client.fetchPlaceDetails())
                .thenThrow(new PlacesFetchException(PlacesFetchException.Reason.TIMEOUT, null));

        MockHttpServletResponse response = send();

        assertThat(response.getStatus()).isEqualTo(200);
        JSONAssert.assertEquals(UNAVAILABLE_JSON, response.getContentAsString(StandardCharsets.UTF_8), JSONCompareMode.STRICT);
        OpenApiContract.assertGetMatches(ReviewsController.PATH, response);
    }

    private MockHttpServletResponse send() throws Exception {
        return mvc.perform(get(ReviewsController.PATH).accept(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }
}
