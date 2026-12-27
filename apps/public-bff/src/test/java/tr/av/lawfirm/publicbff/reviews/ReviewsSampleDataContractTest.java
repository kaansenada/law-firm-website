package tr.av.lawfirm.publicbff.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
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
        "bff.google.places.reviews-sample-data=true",
        "bff.google.places.reviews-enabled=false",
        "bff.google.places.api-key=",
        "bff.google.places.place-id="})
class ReviewsSampleDataContractTest {

    @Autowired MockMvc mvc;
    @MockitoBean PlacesClient client;

    @Test
    void sampleResponseMatchesTheContractWithoutCallingGoogle() throws Exception {
        MockHttpServletResponse response = mvc.perform(get(ReviewsController.PATH)).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("\"status\":\"OK\"");
        OpenApiContract.assertGetMatches(ReviewsController.PATH, response);
        verifyNoInteractions(client);
    }
}
