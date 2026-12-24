package tr.av.lawfirm.bff.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.bff.common.properties.MapsEmbedProperties;
import tr.av.lawfirm.bff.common.properties.OfficeProperties;

@WebMvcTest(OfficeController.class)
@Import(OfficeService.class)
@EnableConfigurationProperties({OfficeProperties.class, MapsEmbedProperties.class})
@TestPropertySource(properties = {
        "bff.office.name=Örnek Hukuk Bürosu",
        "bff.office.address=Örnek Mah. Örnek Cad. No:1, 34000 Beşiktaş/İstanbul",
        "bff.office.phone=",
        "bff.office.place-id=ChIJexamplePlaceId_123",
        "bff.office.opening-hours=Pazartesi–Cuma: 09:00–18:00; Cumartesi, Pazar: Kapalı;",
        "bff.google.maps-embed.api-key=embed-key-not-real",
        "bff.google.places.api-key=places-key-must-never-leak"})
class OfficeContractTest {

    static final OpenApiInteractionValidator CONTRACT = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("..", "contracts", "openapi.yaml").toAbsolutePath().normalize().toUri().toString())
            .build();

    @Autowired MockMvc mvc;
    @MockitoSpyBean OfficeService service;

    @Test
    void officeIs200MatchingTheContractWithPublicCaching() throws Exception {
        MockHttpServletResponse response = send();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=3600, public");
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(body)
                .contains("\"name\":\"Örnek Hukuk Bürosu\"")
                .contains("\"phone\":null")
                .contains("\"openingHours\":[\"Pazartesi–Cuma: 09:00–18:00\",\"Cumartesi, Pazar: Kapalı\"]")
                .contains("key=embed-key-not-real")
                .doesNotContain("places-key-must-never-leak");
        assertMatchesContract(response);
    }

    @Test
    void failureIs500GenericProblemWithoutCaching() throws Exception {
        doThrow(new IllegalStateException("office config broken")).when(service).office();

        MockHttpServletResponse response = send();

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("{\"detail\":\"Lütfen daha sonra tekrar deneyin.\",\"status\":500,"
                        + "\"title\":\"Beklenmeyen bir hata oluştu\"}");
        assertMatchesContract(response);
    }

    private MockHttpServletResponse send() throws Exception {
        return mvc.perform(get(OfficeController.PATH).accept(MediaType.APPLICATION_JSON)).andReturn().getResponse();
    }

    private static void assertMatchesContract(MockHttpServletResponse response) throws Exception {
        SimpleResponse.Builder builder = SimpleResponse.Builder.status(response.getStatus())
                .withContentType(response.getContentType())
                .withBody(response.getContentAsString(StandardCharsets.UTF_8));
        for (String name : response.getHeaderNames()) {
            builder.withHeader(name, response.getHeaders(name));
        }
        ValidationReport report = CONTRACT.validateResponse(OfficeController.PATH, Request.Method.GET, builder.build());
        assertThat(report.hasErrors())
                .as(() -> SimpleValidationReportFormat.getInstance().apply(report))
                .isFalse();
    }
}
