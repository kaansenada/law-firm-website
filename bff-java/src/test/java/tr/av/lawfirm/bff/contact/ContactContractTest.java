package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.SimpleValidationReportFormat;
import com.atlassian.oai.validator.report.ValidationReport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.bff.common.ClockConfig;
import tr.av.lawfirm.bff.privacy.PrivacyNoticeRepository;
import tr.av.lawfirm.bff.privacy.PrivacyNoticeService;

@WebMvcTest(ContactController.class)
@Import({ContactService.class, PrivacyNoticeService.class, ClockConfig.class})
@ExtendWith(OutputCaptureExtension.class)
class ContactContractTest {

    static final String PATH = "/api/v1/contact-requests";

    // WHY: the response additional-properties check is off: it adds additionalProperties: false to each allOf branch of ValidationProblem and rejects valid responses.
    static final OpenApiInteractionValidator CONTRACT = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("..", "contracts", "openapi.yaml").toAbsolutePath().normalize().toUri().toString())
            .withLevelResolver(LevelResolver.create()
                    .withLevel("validation.response.body.schema.additionalProperties", ValidationReport.Level.IGNORE)
                    .build())
            .build();

    // WHY: each test gets its own client IP, so rate-limit buckets never leak between tests.
    static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    static final String VALID = """
            {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","phone":null,
             "message":"Kira sözleşmesi hakkında görüşmek istiyorum.",
             "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean ContactRequestRepository repository;
    @MockitoBean PrivacyNoticeRepository notices;
    @MockitoBean ContactNotifier notifier;

    private String clientIp;

    @BeforeEach
    void setUp() {
        clientIp = "192.0.2." + NEXT_IP.getAndIncrement();
        when(notices.existsByIdAndActiveTrue("2026-12")).thenReturn(true);
        when(repository.save(any())).thenAnswer(inv -> ContactServiceTest.withId(inv.getArgument(0)));
        when(notifier.notifyFirm(any())).thenReturn(true);
    }

    @Test
    void validRequestIs202Received(CapturedOutput output) throws Exception {
        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsString()).isEqualTo("{\"status\":\"RECEIVED\"}");
        assertMatchesContract(VALID, response);
        verify(repository).save(any());
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void filledHoneypotLooksExactlyLikeSuccess() throws Exception {
        String bot = VALID.replace("\"website\":\"\"", "\"website\":\"http://spam.example\"");

        MockHttpServletResponse response = send(bot);

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsString()).isEqualTo("{\"status\":\"RECEIVED\"}");
        assertMatchesContract(bot, response);
        verify(repository, never()).save(any());
        verify(notifier, never()).notifyFirm(any());
    }

    @Test
    void invalidFieldsAre400ValidationProblem(CapturedOutput output) throws Exception {
        String invalid = """
                {"fullName":"A","email":"ayse.test-at-example.com","phone":"abc",
                 "message":"kısa","privacyNoticeRead":false,"privacyNoticeVersion":"12-2026"}
                """;

        MockHttpServletResponse response = send(invalid);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"field\":\"fullName\"", "\"field\":\"email\"", "\"field\":\"phone\"",
                        "\"field\":\"message\"", "\"field\":\"privacyNoticeRead\"", "\"field\":\"privacyNoticeVersion\"")
                .contains("MUST_BE_TRUE", "INVALID_FORMAT", "INVALID_LENGTH")
                .doesNotContain("ayse.test-at-example.com");
        assertResponseMatchesContract(response);
        verify(repository, never()).save(any());
        assertThat(output.getAll()).doesNotContain("ayse.test-at-example.com");
    }

    @Test
    void paddingDoesNotSatisfyTheMinimumLength() throws Exception {
        String padded = """
                {"fullName":"   A   ","email":"ayse.test@example.com","phone":null,
                 "message":"         x","privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
                """;

        MockHttpServletResponse response = send(padded);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"field\":\"fullName\"", "\"field\":\"message\"", "INVALID_LENGTH")
                .doesNotContain("\"field\":\"email\"");
        assertMatchesContract(padded, response);
        verify(repository, never()).save(any());
    }

    @Test
    void paddedValidValuesAreAcceptedAndStoredStripped() throws Exception {
        String padded = """
                {"fullName":"  Ayşe Yılmaz  ","email":"ayse.test@example.com","phone":"+90 212 555 00 00",
                 "message":"   Kira sözleşmesi hakkında görüşmek istiyorum.   ",
                 "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
                """;

        MockHttpServletResponse response = send(padded);

        assertThat(response.getStatus()).isEqualTo(202);
        assertMatchesContract(padded, response);
        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        assertThat(stored.getValue().fullName()).isEqualTo(ContactServiceTest.NAME);
        assertThat(stored.getValue().email()).isEqualTo(ContactServiceTest.EMAIL);
        assertThat(stored.getValue().phone()).isEqualTo(ContactServiceTest.PHONE);
        assertThat(stored.getValue().message()).isEqualTo(ContactServiceTest.MESSAGE);
    }

    @Test
    void whitespaceOnlyPhoneIsAcceptedAndStoredAsNoPhone() throws Exception {
        String blankPhone = """
                {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","phone":"       ",
                 "message":"Kira sözleşmesi hakkında görüşmek istiyorum.",
                 "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
                """;

        MockHttpServletResponse response = send(blankPhone);

        assertThat(response.getStatus()).isEqualTo(202);
        assertMatchesContract(blankPhone, response);
        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        assertThat(stored.getValue().phone()).isNull();
    }

    @Test
    void missingRequiredFieldsAre400Required() throws Exception {
        MockHttpServletResponse response = send("{\"website\":\"\"}");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("REQUIRED");
        assertResponseMatchesContract(response);
    }

    @Test
    void unknownFieldIs400BecauseTheContractForbidsAdditionalProperties() throws Exception {
        String extra = VALID.replace("\"website\":\"\"", "\"website\":\"\",\"subject\":\"x\"");

        MockHttpServletResponse response = send(extra);

        assertThat(response.getStatus()).isEqualTo(400);
        assertResponseMatchesContract(response);
        verify(repository, never()).save(any());
    }

    @Test
    void outdatedNoticeVersionIs409Problem() throws Exception {
        String outdated = VALID.replace("2026-12", "2026-06");

        MockHttpServletResponse response = send(outdated);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains(NoticeVersionMismatchException.TITLE);
        assertMatchesContract(outdated, response);
        verify(repository, never()).save(any());
    }

    @Test
    void sixthRequestFromOneClientIs429WithRetryAfter() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(send(VALID).getStatus()).isEqualTo(202);
        }

        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("120");
        assertMatchesContract(VALID, response);
    }

    @Test
    void rateLimitCountsInvalidRequestsToo() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(send("{}").getStatus()).isEqualTo(400);
        }
        assertThat(send(VALID).getStatus()).isEqualTo(429);
    }

    @Test
    void mailFailureStillAnswers202() throws Exception {
        when(notifier.notifyFirm(any())).thenThrow(new org.springframework.mail.MailSendException("down"));

        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(202);
        assertMatchesContract(VALID, response);
        verify(repository).save(any());
    }

    @Test
    void storageFailureIs500GenericProblem(CapturedOutput output) throws Exception {
        doThrow(new IllegalStateException("mongo down ayse.test@example.com")).when(repository).save(any());

        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("{\"detail\":\"Lütfen daha sonra tekrar deneyin.\",\"status\":500,"
                        + "\"title\":\"Beklenmeyen bir hata oluştu\"}")
                .doesNotContain("IllegalStateException", "mongo down", "ayse.test@example.com", "at tr.av");
        assertMatchesContract(VALID, response);
        ContactServiceTest.assertNoPersonalData(output);
    }

    private MockHttpServletResponse send(String body) throws Exception {
        return mvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(StandardCharsets.UTF_8))
                        .with(request -> {
                            request.setRemoteAddr(clientIp);
                            return request;
                        }))
                .andReturn().getResponse();
    }

    private static void assertMatchesContract(String requestBody, MockHttpServletResponse response) throws Exception {
        SimpleRequest request = SimpleRequest.Builder.post(PATH)
                .withContentType(MediaType.APPLICATION_JSON_VALUE)
                .withBody(requestBody)
                .build();
        report(CONTRACT.validate(request, toSimple(response)));
    }

    private static void assertResponseMatchesContract(MockHttpServletResponse response) throws Exception {
        report(CONTRACT.validateResponse(PATH, Request.Method.POST, toSimple(response)));
    }

    private static SimpleResponse toSimple(MockHttpServletResponse response) throws Exception {
        SimpleResponse.Builder builder = SimpleResponse.Builder.status(response.getStatus())
                .withContentType(response.getContentType())
                .withBody(response.getContentAsString(StandardCharsets.UTF_8));
        for (String name : response.getHeaderNames()) {
            builder.withHeader(name, response.getHeaders(name));
        }
        return builder.build();
    }

    private static void report(ValidationReport report) {
        assertThat(report.hasErrors())
                .as(() -> SimpleValidationReportFormat.getInstance().apply(report))
                .isFalse();
    }
}
