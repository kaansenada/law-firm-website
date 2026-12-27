package tr.av.lawfirm.publicbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

public final class OpenApiContract {

    private static final String SPEC =
            Path.of("..", "..", "contracts", "public-bff.yaml").toAbsolutePath().normalize().toUri().toString();

    private static final OpenApiInteractionValidator STRICT =
            OpenApiInteractionValidator.createForSpecificationUrl(SPEC).build();

    // WHY: the validator adds additionalProperties: false to each allOf branch of ValidationProblem and so rejects valid 400 responses.
    private static final OpenApiInteractionValidator VALIDATION_PROBLEM =
            OpenApiInteractionValidator.createForSpecificationUrl(SPEC)
                    .withLevelResolver(LevelResolver.create()
                            .withLevel("validation.response.body.schema.additionalProperties", ValidationReport.Level.IGNORE)
                            .build())
                    .build();

    private OpenApiContract() {
    }

    public static void assertGetMatches(String path, MockHttpServletResponse response) throws UnsupportedEncodingException {
        assertNoErrors(validatorFor(response).validateResponse(path, Request.Method.GET, toSimple(response)));
    }

    public static void assertPostMatches(String path, String requestBody, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        SimpleRequest request = SimpleRequest.Builder.post(path)
                .withContentType(MediaType.APPLICATION_JSON_VALUE)
                .withBody(requestBody)
                .build();
        assertNoErrors(validatorFor(response).validate(request, toSimple(response)));
    }

    public static void assertPostResponseMatches(String path, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        assertNoErrors(validatorFor(response).validateResponse(path, Request.Method.POST, toSimple(response)));
    }

    private static OpenApiInteractionValidator validatorFor(MockHttpServletResponse response) {
        return response.getStatus() == 400 ? VALIDATION_PROBLEM : STRICT;
    }

    private static SimpleResponse toSimple(MockHttpServletResponse response) throws UnsupportedEncodingException {
        SimpleResponse.Builder builder = SimpleResponse.Builder.status(response.getStatus())
                .withContentType(response.getContentType())
                .withBody(response.getContentAsString(StandardCharsets.UTF_8));
        for (String name : response.getHeaderNames()) {
            builder.withHeader(name, response.getHeaders(name));
        }
        return builder.build();
    }

    private static void assertNoErrors(ValidationReport report) {
        assertThat(report.hasErrors())
                .as(() -> SimpleValidationReportFormat.getInstance().apply(report))
                .isFalse();
    }
}
