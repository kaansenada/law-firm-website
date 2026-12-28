package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.websupport.ContractValidator;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;
import tr.av.lawfirm.websupport.StubContactService;

@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "staff.login.rate-limit=1000/1m")
class MessagesTest {

    private static final ContractValidator CONTRACT = new ContractValidator("staff-bff.yaml");
    private static final ContractValidator SERVICE_CONTRACT = new ContractValidator("contact-service.yaml");
    private static final StubContactService STUB = startStub();
    private static final String TOKEN = "test-only-staff-token-0123456789abcdef";
    private static final String ID = "6766a1b2c3d4e5f601234567";
    private static final String LIST = "/api/v1/messages?status=NEW";
    private static final String ONE = "/api/v1/messages/" + ID;
    private static final String STATUS = ONE + "/status";
    private static final String ANSWERED = "{\"status\":\"ANSWERED\"}";
    private static final String[] PERSONAL = {"Gizli Kisi", "gizli@example.com", "+90 232 111 22 33",
            "cok gizli bir mesaj"};

    @LocalServerPort
    private int port;

    private Browser browser;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
        registry.add("staff.contact-service.url", STUB::url);
    }

    @AfterAll
    static void stopStub() throws IOException {
        STUB.close();
    }

    @BeforeEach
    void logIn() throws Exception {
        browser = new Browser(port);
        browser.get("/api/v1/session");
        assertThat(browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD).statusCode()).isEqualTo(204);
        STUB.answer(500, "", "");
    }

    @Test
    void theListShowsOnlyWhatARowNeeds() throws Exception {
        serviceAnswers(200, page(1, stored("null")));

        HttpResponse<String> response = browser.get(LIST);

        assertAnswer(response, Request.Method.GET, "/api/v1/messages", 200);
        JsonNode body = parsed(response);
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("items", "total", "pageCount");
        assertThat(body.get("items").get(0).propertyNames())
                .containsExactlyInAnyOrder("id", "fullName", "createdAt", "preview");
        assertThat(body.get("items").get(0).get("preview").asString()).isEqualTo("Bu cok gizli bir mesaj");
        assertServiceCall("GET", "/contact-requests?status=NEW&page=1", SimpleRequest.Builder.get("/contact-requests")
                .withQueryParam("status", "NEW").withQueryParam("page", "1"));
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 0", "20, 20, 1", "21, 1, 2"})
    void thePageCountComesFromTheTotal(int total, int onPage, int pageCount) throws Exception {
        serviceAnswers(200, page(total, IntStream.range(0, onPage).mapToObj(i -> stored("null"))
                .toArray(String[]::new)));

        HttpResponse<String> response = browser.get("/api/v1/messages?status=ANSWERED&page=" + Math.max(1, pageCount));

        assertAnswer(response, Request.Method.GET, "/api/v1/messages", 200);
        assertThat(parsed(response).get("pageCount").asInt()).isEqualTo(pageCount);
        assertThat(parsed(response).get("total").asInt()).isEqualTo(total);
        assertThat(parsed(response).get("items").size()).isEqualTo(onPage);
    }

    @Test
    void anEmojiAtTheLimitStaysWholeAndWithinTheContract() throws Exception {
        String emoji = "\uD83D\uDE00";
        serviceAnswers(200, page(1, stored("null").replace("Bu cok\\r\\ngizli bir mesaj", emoji.repeat(150))));

        HttpResponse<String> response = browser.get(LIST);

        assertAnswer(response, Request.Method.GET, "/api/v1/messages", 200);
        assertThat(parsed(response).get("items").get(0).get("preview").asString()).isEqualTo(emoji.repeat(99) + "…");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"+90 232 111 22 33\""})
    void oneMessageHasNoInternalFields(String phone) throws Exception {
        serviceAnswers(200, stored(phone).replace("{\"id\"", "{\"addedLater\":true,\"id\""));

        HttpResponse<String> response = browser.get(ONE);

        assertAnswer(response, Request.Method.GET, ONE, 200);
        assertThat(parsed(response).propertyNames()).containsExactlyInAnyOrder(
                "id", "fullName", "email", "phone", "message", "createdAt", "status");
        assertThat(parsed(response).get("message").asString()).isEqualTo("Bu cok\r\ngizli bir mesaj");
        assertThat(parsed(response).get("phone").isNull()).isEqualTo("null".equals(phone));
        assertServiceCall("GET", "/contact-requests/" + ID, SimpleRequest.Builder.get("/contact-requests/" + ID));
    }

    @Test
    void aStatusChangeIsPassedOn() throws Exception {
        serviceAnswers(204, "");

        HttpResponse<String> response = browser.send("PUT", STATUS, ANSWERED);

        assertAnswer(response, Request.Method.PUT, STATUS, 204);
        assertThat(STUB.received).singleElement().satisfies(call -> assertThat(call.body()).isEqualTo(ANSWERED));
        assertServiceCall("PUT", "/contact-requests/" + ID + "/status",
                SimpleRequest.Builder.put("/contact-requests/" + ID + "/status")
                        .withContentType("application/json").withBody(ANSWERED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "6766a1b2c3d4e5f60123456", "6766a1b2c3d4e5f6012345678", "6766a1b2c3d4e5f60123456g",
            "6766a1b2c3d4e5f601234567%3Fpage=1"})
    void anIdThatIsNotAnIdIs404WithoutACall(String id) throws Exception {
        String path = "/api/v1/messages/" + id;

        HttpResponse<String> opened = browser.get(path);
        HttpResponse<String> changed = browser.send("PUT", path + "/status", ANSWERED);

        assertThat(opened.statusCode()).isEqualTo(404);
        assertThat(changed.statusCode()).isEqualTo(404);
        assertThat(opened.body()).contains("Mesaj bulunamadı");
        assertThat(STUB.received).isEmpty();
    }

    @Test
    void aMessageTheServiceDoesNotHaveIs404() throws Exception {
        serviceAnswers(404, "{\"title\":\"Not Found\",\"status\":404}");
        HttpResponse<String> opened = browser.get(ONE);
        assertAnswer(opened, Request.Method.GET, ONE, 404);

        serviceAnswers(404, "");
        assertAnswer(browser.send("PUT", STATUS, ANSWERED), Request.Method.PUT, STATUS, 404);
    }

    @ParameterizedTest
    @ValueSource(ints = {201, 204, 301, 307, 400, 401, 403, 409, 500, 503})
    void anUnexpectedStatusIs502ForEveryCall(int status, CapturedOutput output) throws Exception {
        // WHY: HTTP forbids a body on a 204, and the client would fail on one for the wrong reason.
        String body = status == 204 ? "" : page(1, stored("null"));
        if (status != 204) {
            assertUnavailable(status, body, "PUT", STATUS);
        }
        assertUnavailable(status, body, "GET", LIST);
        assertUnavailable(status, body, "GET", ONE);

        assertThat(output).contains("contact_service.call_failed status=" + status);
        assertNoPersonalData(output);
    }

    @Test
    void aStatusAnswerOtherThan204Or404IsNotASuccess() throws Exception {
        assertUnavailable(200, "", "PUT", STATUS);
    }

    @Test
    void a404ForTheListIsAFailureNotAMissingMessage() throws Exception {
        assertUnavailable(404, "", "GET", LIST);
    }

    @Test
    void anAnswerThatCannotBeReadIs502(CapturedOutput output) throws Exception {
        String good = stored("null");
        List<String> messages = new ArrayList<>(List.of("", "null", "{}", "not json Gizli Kisi", good + "x",
                good.replace("\"phone\":null,", ""),
                good.replace("\"status\":\"NEW\"", "\"status\":\"Gizli Kisi\""),
                good.replace("2026-12-21T10:15:30Z", "gizli@example.com")));
        for (String field : new String[] {"id", "fullName", "email", "message", "createdAt", "status"}) {
            messages.add(good.replaceFirst("\"" + field + "\":\"[^\"]*\"", "\"" + field + "\":null"));
            messages.add(good.replaceFirst("\"" + field + "\":", "\"other\":"));
        }
        for (String body : messages) {
            assertUnavailable(200, body, "GET", ONE);
        }
        for (String body : new String[] {"{}", "{\"items\":[]}", "{\"total\":0}", "{\"items\":null,\"total\":0}",
                "{\"items\":[null],\"total\":1}", "{\"items\":[],\"total\":null}", page(1, "{}")}) {
            assertUnavailable(200, body, "GET", LIST);
        }

        assertThat(output).contains("contact_service.call_failed type=");
        assertNoPersonalData(output);
    }

    @ParameterizedTest
    @CsvSource({"cut off, false", "stalled, true"})
    void aBodyThatNeverCompletesIs502(String kind, boolean stayOpen, CapturedOutput output) throws Exception {
        STUB.answerRaw("HTTP/1.1 200 OK\r\nContent-Length: 5000\r\n\r\n" + stored("null"), stayOpen);

        assertAnswer(browser.get(ONE), Request.Method.GET, ONE, 502);

        assertNoPersonalData(output);
    }

    @Test
    void aDroppedStatusChangeIsSentOnceAndIs502(CapturedOutput output) throws Exception {
        STUB.answerRaw("", false);

        assertAnswer(browser.send("PUT", STATUS, ANSWERED), Request.Method.PUT, STATUS, 502);

        assertThat(STUB.received).hasSize(1);
        assertThat(output).contains("contact_service.call_failed type=java.io.IOException");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?page=1", "?status=new", "?status=DONE", "?status=NEW&status=ANSWERED",
            "?status=NEW&page=0", "?status=NEW&page=100001", "?status=NEW&page=abc"})
    void aBadListParameterIsATurkish400WithoutACall(String query) throws Exception {
        HttpResponse<String> response = browser.get("/api/v1/messages" + query);

        assertAnswer(response, Request.Method.GET, "/api/v1/messages", 400);
        assertThat(response.body()).contains("Geçersiz istek", "errors");
        assertThat(STUB.received).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":\"DONE\"}", "{\"status\":0}", "not json",
            "{\"status\":\"NEW\",\"extra\":1}"})
    void aBadStatusBodyIs400WithoutACall(String body) throws Exception {
        assertAnswer(browser.send("PUT", STATUS, body), Request.Method.PUT, STATUS, 400);

        assertThat(STUB.received).isEmpty();
    }

    @Test
    void aStatusChangeOfTheWrongContentTypeIs415WithoutACall() throws Exception {
        HttpResponse<String> response = browser.with("Content-Type", "text/plain").send("PUT", STATUS, ANSWERED);

        assertAnswer(response, Request.Method.PUT, STATUS, 415);
        assertThat(response.body()).contains("Desteklenmeyen içerik türü");
        assertThat(STUB.received).isEmpty();
    }

    @Test
    void anOversizedStatusChangeIs413WithoutACall() throws Exception {
        HttpResponse<String> response = browser.send("PUT", STATUS,
                ANSWERED + " ".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES));

        assertAnswer(response, Request.Method.PUT, STATUS, 413);
        assertThat(STUB.received).isEmpty();
    }

    @Test
    void theLogsNameTheMessageIdAndNothingElseAboutIt(CapturedOutput output) throws Exception {
        serviceAnswers(200, page(1, stored("\"+90 232 111 22 33\"")));
        browser.get(LIST);
        serviceAnswers(200, stored("\"+90 232 111 22 33\""));
        browser.get(ONE);
        serviceAnswers(204, "");
        browser.send("PUT", STATUS, ANSWERED);

        assertThat(output).contains("message.opened id=" + ID, "message.status_changed id=" + ID + " status=ANSWERED");
        assertNoPersonalData(output);
    }

    private void assertUnavailable(int status, String body, String method, String path) throws Exception {
        serviceAnswers(status, body);

        HttpResponse<String> response = browser.send(method, path, "PUT".equals(method) ? ANSWERED : null);

        assertThat(response.statusCode()).as("%s %s after %d %s", method, path, status, body).isEqualTo(502);
        assertThat(response.body()).contains("Mesajlara ulaşılamıyor",
                "Mesaj servisi yanıt vermiyor. Lütfen daha sonra tekrar deneyiniz.");
        assertNoPersonalData(response.body());
        assertAnswer(response, Request.Method.valueOf(method), path.split("\\?")[0], 502);
    }

    private static void serviceAnswers(int status, String body) {
        STUB.answer(status, "Content-Type: application/json\r\n", body);
    }

    private static void assertAnswer(HttpResponse<String> response, Request.Method method, String path, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        CONTRACT.assertResponseMatches(path, method, response);
    }

    private static void assertServiceCall(String method, String target, SimpleRequest.Builder request) {
        assertThat(STUB.received).singleElement().satisfies(call -> assertThat(call.head())
                .startsWith(method + " " + target + " HTTP/1.1\r\n")
                .contains("Authorization: Bearer " + TOKEN));
        SERVICE_CONTRACT.assertRequestMatches(request.withHeader("Authorization", "Bearer " + TOKEN).build());
    }

    private static void assertNoPersonalData(CharSequence text) {
        assertThat(text.toString()).doesNotContain(PERSONAL);
    }

    private static JsonNode parsed(HttpResponse<String> response) {
        return JsonMapper.shared().readTree(response.body());
    }

    private static String stored(String phone) {
        return """
                {"id":"%s","fullName":"Gizli Kisi","email":"gizli@example.com","phone":%s,\
                "message":"Bu cok\\r\\ngizli bir mesaj","privacyNoticeVersion":"2026-12",\
                "createdAt":"2026-12-21T10:15:30Z","status":"NEW","notificationPending":true}""".formatted(ID, phone);
    }

    private static String page(int total, String... items) {
        return "{\"items\":[" + List.of(items).stream().collect(Collectors.joining(",")) + "],\"total\":" + total + "}";
    }

    private static StubContactService startStub() {
        try {
            return new StubContactService();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
