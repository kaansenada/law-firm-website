package tr.av.lawfirm.bff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.junit.jupiter.api.Nested;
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
import tr.av.lawfirm.bff.common.properties.GooglePlacesProperties;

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

    static final OpenApiInteractionValidator CONTRACT = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("..", "contracts", "openapi.yaml").toAbsolutePath().normalize().toUri().toString())
            .build();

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

        MockHttpServletResponse response = send(mvc);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"status\":\"OK\"", "\"averageRating\":4.8", "\"totalCount\":23",
                        "\"relativeTime\":\"1 ay önce\"", "\"authorUri\":\"https://www.google.com/maps/contrib/")
                .doesNotContain(ReviewsFixtures.API_KEY, "Örnek Kişi 6", "originalText", "authorAttribution");
        assertMatchesContract(response);
    }

    @Test
    void okWithNullOptionalFieldsMatchesTheContract() throws Exception {
        PlaceDetails.GoogleReview r = ReviewsFixtures.review(1);
        when(client.fetchPlaceDetails()).thenReturn(new PlaceDetails(null, null, null, List.of(
                new PlaceDetails.GoogleReview(3.0, r.relativePublishTimeDescription(), r.text(), null,
                        new PlaceDetails.AuthorAttribution("Örnek Kişi", null, null), null))));

        MockHttpServletResponse response = send(mvc);

        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"averageRating\":null", "\"authorUri\":null", "\"publishTime\":null");
        assertMatchesContract(response);
    }

    @Test
    void googleFailureIsUnavailableMatchingTheContract() throws Exception {
        when(client.fetchPlaceDetails())
                .thenThrow(new PlacesFetchException(PlacesFetchException.Reason.TIMEOUT, null));

        MockHttpServletResponse response = send(mvc);

        assertThat(response.getStatus()).isEqualTo(200);
        JSONAssert.assertEquals(UNAVAILABLE_JSON, response.getContentAsString(StandardCharsets.UTF_8), JSONCompareMode.STRICT);
        assertMatchesContract(response);
    }

    @Nested
    @TestPropertySource(properties = "bff.google.places.reviews-enabled=false")
    class FlagOff {

        // WHY: mvc and client are the outer fields, injected from this nested class's own context.
        @Test
        void unavailableWithoutCallingGoogle() throws Exception {
            MockHttpServletResponse response = send(mvc);

            assertThat(response.getStatus()).isEqualTo(200);
            JSONAssert.assertEquals(UNAVAILABLE_JSON, response.getContentAsString(StandardCharsets.UTF_8), JSONCompareMode.STRICT);
            assertMatchesContract(response);
            verifyNoInteractions(client);
        }
    }

    private static MockHttpServletResponse send(MockMvc mvc) throws Exception {
        return mvc.perform(get(ReviewsController.PATH).accept(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }

    private static void assertMatchesContract(MockHttpServletResponse response) throws Exception {
        SimpleResponse.Builder builder = SimpleResponse.Builder.status(response.getStatus())
                .withContentType(response.getContentType())
                .withBody(response.getContentAsString(StandardCharsets.UTF_8));
        for (String name : response.getHeaderNames()) {
            builder.withHeader(name, response.getHeaders(name));
        }
        ValidationReport report = CONTRACT.validateResponse(ReviewsController.PATH, Request.Method.GET, builder.build());
        assertThat(report.hasErrors())
                .as(() -> SimpleValidationReportFormat.getInstance().apply(report))
                .isFalse();
    }
}
