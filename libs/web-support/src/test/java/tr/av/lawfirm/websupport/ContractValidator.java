package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;
import java.io.UnsupportedEncodingException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

public final class ContractValidator {

    private final OpenApiInteractionValidator strict;

    // WHY: the validator adds additionalProperties: false to each allOf branch of ValidationProblem and so rejects valid 400 responses.
    private final OpenApiInteractionValidator validationProblem;

    public ContractValidator(String contractFile) {
        String spec = Path.of("..", "..", "contracts", contractFile).toAbsolutePath().normalize().toUri().toString();
        this.strict = OpenApiInteractionValidator.createForSpecificationUrl(spec).build();
        this.validationProblem = OpenApiInteractionValidator.createForSpecificationUrl(spec)
                .withLevelResolver(LevelResolver.create()
                        .withLevel("validation.response.body.schema.additionalProperties", ValidationReport.Level.IGNORE)
                        .build())
                .build();
    }

    public void assertResponseMatches(String path, Request.Method method, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        assertNoErrors(validatorFor(response.getStatus()).validateResponse(path, method, toSimple(response)));
    }

    public void assertResponseMatches(String path, Request.Method method, HttpResponse<String> response) {
        SimpleResponse.Builder builder = SimpleResponse.Builder.status(response.statusCode())
                .withBody(response.body());
        response.headers().map().forEach((name, values) -> builder.withHeader(name, values));
        assertNoErrors(validatorFor(response.statusCode()).validateResponse(path, method, builder.build()));
    }

    public void assertMatches(SimpleRequest request, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        assertNoErrors(validatorFor(response.getStatus()).validate(request, toSimple(response)));
    }

    public void assertRequestMatches(SimpleRequest request) {
        assertNoErrors(strict.validateRequest(request));
    }

    private OpenApiInteractionValidator validatorFor(int status) {
        return status == 400 ? validationProblem : strict;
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
