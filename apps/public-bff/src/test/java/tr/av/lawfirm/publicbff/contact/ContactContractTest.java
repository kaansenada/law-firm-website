package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;
import tr.av.lawfirm.publicbff.OpenApiContract;

@WebMvcTest(ContactController.class)
@Import(ContactService.class)
@ExtendWith(OutputCaptureExtension.class)
class ContactContractTest {

    static final String PATH = "/api/v1/contact-requests";

    // WHY: each test gets its own client IP, so rate-limit buckets never leak between tests.
    static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    static final String VALID = """
            {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","phone":null,
             "message":"Kira sözleşmesi hakkında görüşmek istiyorum.",
             "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean ContactServiceClient client;

    private String clientIp;

    @BeforeEach
    void setUp() {
        clientIp = "192.0.2." + NEXT_IP.getAndIncrement();
        doThrow(new NoticeVersionMismatchException()).when(client)
                .submit(argThat(request -> request != null && !"2026-12".equals(request.privacyNoticeVersion())));
    }

    @Test
    void validRequestIs202Received(CapturedOutput output) throws Exception {
        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsString()).isEqualTo("{\"status\":\"RECEIVED\"}");
        OpenApiContract.assertPostMatches(PATH, VALID, response);
        verify(client).submit(any());
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void filledHoneypotLooksExactlyLikeSuccess() throws Exception {
        String bot = VALID.replace("\"website\":\"\"", "\"website\":\"http://spam.example\"");

        MockHttpServletResponse response = send(bot);

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsString()).isEqualTo("{\"status\":\"RECEIVED\"}");
        OpenApiContract.assertPostMatches(PATH, bot, response);
        verifyNoInteractions(client);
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
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
        assertThat(output.getAll()).doesNotContain("ayse.test-at-example.com");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"privacyNoticeRead\":true | \"privacyNoticeRead\":\"true\"",
            "\"privacyNoticeRead\":true | \"privacyNoticeRead\":1",
            "\"message\":\"Kira sözleşmesi hakkında görüşmek istiyorum.\" | \"message\":1234567890",
            "\"fullName\":\"Ayşe Yılmaz\" | \"fullName\":true",
            "\"fullName\":\"Ayşe Yılmaz\" | \"fullName\":12.5"})
    void aValueOfTheWrongJsonTypeIs400AndNothingIsForwarded(String right, String wrong) throws Exception {
        String body = VALID.replace(right, wrong);
        assertThat(body).isNotEqualTo(VALID);

        MockHttpServletResponse response = send(body);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("İstek gövdesi okunamadı.");
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "fullName | Ayşe\\nYılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\tYılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u2028Yılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u2029Yılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u0085Yılmaz | INVALID_FORMAT",
            "email | a@b | INVALID_FORMAT",
            "email | '' | REQUIRED"})
    void aRefusedValueIs400WithOneErrorAndNothingIsForwarded(String field, String value, String code) throws Exception {
        String body = with(field, value);

        MockHttpServletResponse response = send(body);

        assertThat(response.getStatus()).isEqualTo(400);
        String problem = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<List<String>>read(problem, "$.errors[*].field")).containsExactly(field);
        assertThat(JsonPath.<List<String>>read(problem, "$.errors[*].code")).containsExactly(code);
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "fullName | Şükrü Çağrı Öztürk", "fullName | क्\\u200Dष नाम", "fullName | '  Ayşe Yılmaz\\n'", "email | a@b.co"})
    void anOrdinaryValueIsAccepted(String field, String value) throws Exception {
        MockHttpServletResponse response = send(with(field, value));

        assertThat(response.getStatus()).isEqualTo(202);
        verify(client).submit(any());
    }

    @Test
    void aFilledHoneypotOfAnyLengthLooksLikeSuccess() throws Exception {
        String bot = with("website", "w".repeat(5000));

        MockHttpServletResponse response = send(bot);

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsString()).isEqualTo("{\"status\":\"RECEIVED\"}");
        OpenApiContract.assertPostMatches(PATH, bot, response);
        verifyNoInteractions(client);
    }

    // WHY: the value goes into the JSON as written, so an escape stays an escape.
    private static String with(String field, String value) {
        String body = VALID.replaceFirst("\"" + field + "\":\"[^\"]*\"",
                Matcher.quoteReplacement("\"" + field + "\":\"" + value + "\""));
        assertThat(body).isNotEqualTo(VALID);
        return body;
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
        OpenApiContract.assertPostMatches(PATH, padded, response);
        verifyNoInteractions(client);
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
        OpenApiContract.assertPostMatches(PATH, padded, response);
        ArgumentCaptor<ContactRequest> stored = ArgumentCaptor.forClass(ContactRequest.class);
        verify(client).submit(stored.capture());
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
        OpenApiContract.assertPostMatches(PATH, blankPhone, response);
        ArgumentCaptor<ContactRequest> stored = ArgumentCaptor.forClass(ContactRequest.class);
        verify(client).submit(stored.capture());
        assertThat(stored.getValue().phone()).isNull();
    }

    @Test
    void missingRequiredFieldsAre400Required() throws Exception {
        MockHttpServletResponse response = send("{\"website\":\"\"}");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("REQUIRED");
        OpenApiContract.assertPostResponseMatches(PATH, response);
    }

    @Test
    void unknownFieldIs400BecauseTheContractForbidsAdditionalProperties() throws Exception {
        String extra = VALID.replace("\"website\":\"\"", "\"website\":\"\",\"subject\":\"x\"");

        MockHttpServletResponse response = send(extra);

        assertThat(response.getStatus()).isEqualTo(400);
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
    }

    @Test
    void aWrongContentTypeIs415Problem() throws Exception {
        MockHttpServletResponse response = mvc.perform(post(PATH).contentType(MediaType.TEXT_PLAIN).content(VALID))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(415);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("Desteklenmeyen içerik türü");
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
    }

    @Test
    void aBodyOverTheLimitIs413Problem(CapturedOutput output) throws Exception {
        MockHttpServletResponse response = send(VALID + " ".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES));

        assertThat(response.getStatus()).isEqualTo(413);
        OpenApiContract.assertPostResponseMatches(PATH, response);
        verifyNoInteractions(client);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void theLargestValidRequestWithEveryCharacterEscapedIsAccepted() throws Exception {
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(57) + ".com";
        String body = "{" + field("fullName", "a".repeat(100)) + "," + field("email", email) + ","
                + field("phone", "+" + "1".repeat(20)) + "," + field("message", "ş".repeat(2000)) + ","
                + "\"" + escaped("privacyNoticeRead") + "\":true," + field("privacyNoticeVersion", "2026-12") + ","
                + field("website", "w".repeat(200)) + "}";

        assertThat(body.length()).isBetween(15_000, RequestSizeLimitFilter.MAX_BODY_BYTES / 2);
        assertThat(send(body).getStatus()).isEqualTo(202);
    }

    private static String field(String name, String value) {
        return "\"" + escaped(name) + "\":\"" + escaped(value) + "\"";
    }

    private static String escaped(String text) {
        return text.chars().mapToObj("\\u%04x"::formatted).collect(Collectors.joining());
    }

    @Test
    void outdatedNoticeVersionIs409Problem() throws Exception {
        String outdated = VALID.replace("2026-12", "2026-06");

        MockHttpServletResponse response = send(outdated);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains(NoticeVersionMismatchException.TITLE);
        OpenApiContract.assertPostMatches(PATH, outdated, response);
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
        OpenApiContract.assertPostMatches(PATH, VALID, response);
    }

    @Test
    void rateLimitCountsInvalidRequestsToo() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(send("{}").getStatus()).isEqualTo(400);
        }
        assertThat(send(VALID).getStatus()).isEqualTo(429);
    }

    @Test
    void forwardingFailureIs500GenericProblem(CapturedOutput output) throws Exception {
        doThrow(new IllegalStateException("contact service down ayse.test@example.com")).when(client).submit(any());

        MockHttpServletResponse response = send(VALID);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("{\"detail\":\"Lütfen daha sonra tekrar deneyin.\",\"status\":500,"
                        + "\"title\":\"Beklenmeyen bir hata oluştu\"}")
                .doesNotContain("IllegalStateException", "contact service down", "ayse.test@example.com", "at tr.av");
        OpenApiContract.assertPostMatches(PATH, VALID, response);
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
}
