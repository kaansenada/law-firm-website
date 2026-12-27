package tr.av.lawfirm.publicbff.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.publicbff.OpenApiContract;
import tr.av.lawfirm.publicbff.common.properties.MapsEmbedProperties;
import tr.av.lawfirm.publicbff.common.properties.OfficeProperties;

@WebMvcTest(OfficeController.class)
@Import(OfficeService.class)
@EnableConfigurationProperties({OfficeProperties.class, MapsEmbedProperties.class})
@TestPropertySource(properties = {
        "bff.office.name=Örnek Hukuk Bürosu",
        "bff.office.address=Örnek Mah. Örnek Cad. No:1, 34000 Beşiktaş/İstanbul",
        "bff.office.place-id=ChIJexamplePlaceId_123",
        "bff.office.opening-hours=",
        "bff.office.latitude=",
        "bff.office.longitude=",
        "bff.google.maps-embed.api-key=",
        "bff.google.places.api-key=places-key-must-never-leak"})
class OfficeKeylessContractTest {

    @Autowired MockMvc mvc;

    @Test
    void withoutOptionalSettingsTheOfficeStillMatchesTheContractWithTheKeylessMap() throws Exception {
        MockHttpServletResponse response = mvc.perform(get(OfficeController.PATH).accept(MediaType.APPLICATION_JSON))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"embedUrl\":\"https://www.google.com/maps?q=%C3%96rnek%20Hukuk%20B%C3%BCrosu%2C%20"
                        + "%C3%96rnek%20Mah.%20%C3%96rnek%20Cad."
                        + "%20No%3A1%2C%2034000%20Be%C5%9Fikta%C5%9F%2F%C4%B0stanbul&output=embed&hl=tr\"")
                .contains("\"openingHours\":[]", "\"openingPeriods\":[]", "\"latitude\":null", "\"longitude\":null")
                .doesNotContain("key=")
                .doesNotContain("places-key-must-never-leak");
        OpenApiContract.assertGetMatches(OfficeController.PATH, response);
    }
}
