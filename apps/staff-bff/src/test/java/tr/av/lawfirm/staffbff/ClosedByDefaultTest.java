package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import jakarta.servlet.ServletContext;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tr.av.lawfirm.websupport.ContractValidator;

// WHY: real HTTP, because the cookies, the security filters and the session come from the running server.
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FailingRoute.class)
class ClosedByDefaultTest {

    private static final ContractValidator CONTRACT = new ContractValidator("staff-bff.yaml");
    private static final String MESSAGE_PATH = "/api/v1/messages/0123456789abcdef01234567";
    private static final String CSRF = "3f0d6a52-test-only-csrf-value";

    private final HttpClient http = HttpClient.newHttpClient();

    @Autowired
    private ServletContext context;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void account(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
        registry.add("staff.login.rate-limit", () -> "1000/1m");
    }

    @Test
    void healthIsOpenWithoutDetails() throws Exception {
        HttpResponse<String> response = send("GET", "/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"UP\"").doesNotContain("components");
    }

    @Test
    void anAnonymousSessionCheckGets401AndTheCsrfCookieButNoSession() throws Exception {
        HttpResponse<String> response = send("GET", "/api/v1/session");

        assertProblem(response, 401, "Oturum açmanız gerekiyor",
                "Oturumunuz yok veya süresi dolmuş. Lütfen tekrar giriş yapınız.");
        CONTRACT.assertResponseMatches("/api/v1/session", Request.Method.GET, response);
        assertThat(cookies(response)).singleElement().satisfies(cookie -> assertThat(cookie)
                .startsWith("XSRF-TOKEN=")
                .contains("Path=/", "Secure", "SameSite=Strict")
                .doesNotContain("HttpOnly", "Max-Age", "Expires"));
    }

    @Test
    void aSessionCheckSetsTheCsrfCookieEvenWhenTheCallerHasOne() throws Exception {
        HttpResponse<String> response = send("GET", "/api/v1/session", "Cookie", "XSRF-TOKEN=" + CSRF);

        assertThat(cookies(response)).singleElement().satisfies(cookie ->
                assertThat(cookie).startsWith("XSRF-TOKEN=" + CSRF + ";"));
    }

    @Test
    void aLoggedInCallerGets200WithAProtectedSessionCookie() throws Exception {
        HttpResponse<String> login = logIn();
        assertThat(cookies(login)).filteredOn(cookie -> cookie.startsWith("STAFF_SESSION="))
                .singleElement().satisfies(cookie -> assertThat(cookie)
                        .contains("Path=/", "Secure", "HttpOnly", "SameSite=Strict")
                        .doesNotContain("Max-Age", "Expires"));
        assertThat(context.getSessionTimeout()).as("minutes without use").isEqualTo(30);

        HttpResponse<String> response = send("GET", "/api/v1/session", "Cookie", session(login));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"authenticated\":true}");
        assertThat(cookies(response)).singleElement().satisfies(cookie -> assertThat(cookie).startsWith("XSRF-TOKEN="));
        assertNoStore(response);
        CONTRACT.assertResponseMatches("/api/v1/session", Request.Method.GET, response);
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/messages?status=NEW",
            "GET, " + MESSAGE_PATH,
            "GET, /api/v1/unknown",
            "GET, /",
            "GET, /error",
            "GET, /login",
            "GET, /actuator",
            "GET, /actuator/env",
            "GET, /actuator/health/liveness",
            "OPTIONS, /api/v1/session",
            "HEAD, /api/v1/session"})
    void everyOtherPathNeedsASession(String method, String path) throws Exception {
        HttpResponse<String> response = send(method, path, "Authorization", "Basic b3JuZWs6b3JuZWs=");

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().allValues("Location")).isEmpty();
        assertThat(response.headers().allValues("WWW-Authenticate")).isEmpty();
        assertThat(response.headers().allValues("Access-Control-Allow-Origin")).isEmpty();
        assertThat(cookies(response)).noneMatch(cookie -> cookie.contains("SESSION"));
        assertNoStore(response);
        if (!"HEAD".equals(method)) {
            assertProblem(response, 401, "Oturum açmanız gerekiyor",
                    "Oturumunuz yok veya süresi dolmuş. Lütfen tekrar giriş yapınız.");
            CONTRACT.assertResponseMatches(MESSAGE_PATH, Request.Method.GET, response);
        }
    }

    @Test
    void aSessionIdTheServerDoesNotKnowIsRefused() throws Exception {
        assertThat(send("GET", MESSAGE_PATH, "Cookie", "STAFF_SESSION=0123456789").statusCode()).isEqualTo(401);
    }

    @ParameterizedTest
    @CsvSource({
            "DELETE, /api/v1/session",
            "POST, /api/v1/session",
            "PUT, " + MESSAGE_PATH + "/status",
            "PATCH, /api/v1/unknown",
            "POST, /logout"})
    void aChangeWithoutTheMatchingCsrfTokenIsRefusedWithOrWithoutASession(String method, String path)
            throws Exception {
        String session = session(logIn());

        for (String[] headers : new String[][] {
                {},
                {"Cookie", session},
                {"Cookie", "XSRF-TOKEN=" + CSRF},
                {"X-XSRF-TOKEN", CSRF},
                {"Cookie", "XSRF-TOKEN=" + CSRF + "; " + session, "X-XSRF-TOKEN", "another-value"}}) {
            HttpResponse<String> response = send(method, path, headers);

            assertProblem(response, 403, "İstek reddedildi",
                    "Güvenlik doğrulaması başarısız oldu. Lütfen sayfayı yenileyip tekrar deneyiniz.");
            CONTRACT.assertResponseMatches("/api/v1/session", Request.Method.DELETE, response);
        }
    }

    @Test
    void aMatchingCsrfTokenWithoutASessionIsStillNotLoggedIn() throws Exception {
        HttpResponse<String> response = send("DELETE", "/api/v1/session",
                "Cookie", "XSRF-TOKEN=" + CSRF, "X-XSRF-TOKEN", CSRF);

        assertThat(response.statusCode()).isEqualTo(401);
        CONTRACT.assertResponseMatches("/api/v1/session", Request.Method.DELETE, response);
    }

    @Test
    void anUnknownPathIsTheContracts404ForALoggedInCaller() throws Exception {
        HttpResponse<String> response = send("GET", "/api/v1/unknown", "Cookie", session(logIn()));

        assertProblem(response, 404, "Mesaj bulunamadı",
                "Bu mesaj artık yok. Saklama süresi dolduğu için silinmiş olabilir.");
        assertThat(response.body()).doesNotContain("static resource");
        CONTRACT.assertResponseMatches(MESSAGE_PATH, Request.Method.GET, response);
    }

    @Test
    void anUnexpectedFailureIsTheContractsGeneric500() throws Exception {
        HttpResponse<String> response = send("GET", "/api/v1/test-failure",
                "Cookie", session(logIn()));

        assertProblem(response, 500, "Beklenmeyen bir hata oluştu", "Lütfen daha sonra tekrar deneyin.");
        CONTRACT.assertResponseMatches("/api/v1/session", Request.Method.GET, response);
    }

    @Test
    void theLogsHoldNoAccountNameHashOrTokenAndNoGeneratedPassword(CapturedOutput output) throws Exception {
        send("GET", "/api/v1/session");
        send("DELETE", "/api/v1/session");
        send("GET", MESSAGE_PATH);

        assertThat(output.getAll()).doesNotContain("ornek-kullanici", "testonlyhash", "test-only-staff-token",
                "generated security password");
    }

    private HttpResponse<String> send(String method, String path, String... headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (headers.length > 0) {
            request.headers(headers);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> logIn() throws IOException, InterruptedException {
        Browser browser = new Browser(port);
        browser.get("/api/v1/session");
        return browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);
    }

    private static List<String> cookies(HttpResponse<String> response) {
        return response.headers().allValues("Set-Cookie");
    }

    private static String session(HttpResponse<String> login) {
        return cookies(login).stream().filter(cookie -> cookie.startsWith("STAFF_SESSION="))
                .findFirst().orElseThrow().split(";")[0];
    }

    private static void assertNoStore(HttpResponse<String> response) {
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
    }

    private static void assertProblem(HttpResponse<String> response, int status, String title, String detail) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(type ->
                assertThat(type).startsWith("application/problem+json"));
        assertThat(response.body()).contains("\"title\":\"" + title + "\"", "\"detail\":\"" + detail + "\"",
                "\"status\":" + status);
        assertNoStore(response);
    }
}
