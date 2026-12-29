package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import java.io.IOException;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tr.av.lawfirm.websupport.ContractValidator;

@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "staff.login.rate-limit=1000/1m")
class SessionTest {

    private static final ContractValidator CONTRACT = new ContractValidator("staff-bff.yaml");
    private static final String PATH = "/api/v1/session";

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void account(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
    }

    @Test
    void aWholeVisitInTheOrderABrowserMakesIt() throws Exception {
        Browser browser = new Browser(port);
        assertAnswer(browser.get(PATH), Request.Method.GET, 401);
        String anonymousToken = browser.cookies.get("XSRF-TOKEN");

        HttpResponse<String> login = browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);
        assertAnswer(login, Request.Method.POST, 204);
        String session = browser.cookies.get("STAFF_SESSION");
        String token = browser.cookies.get("XSRF-TOKEN");
        assertThat(session).isNotBlank();
        assertThat(token).isNotBlank().isNotEqualTo(anonymousToken);
        assertAnswer(browser.get(PATH), Request.Method.GET, 200);

        HttpResponse<String> stale = browser.sendWithToken("DELETE", PATH, anonymousToken);
        assertThat(stale.statusCode()).as("the token from before the login").isEqualTo(403);
        assertAnswer(browser.get(PATH), Request.Method.GET, 200);

        assertAnswer(browser.send("DELETE", PATH, null), Request.Method.DELETE, 204);
        assertThat(browser.cookies.get("XSRF-TOKEN")).isNotBlank().isNotEqualTo(token);
        browser.cookies.put("STAFF_SESSION", session);
        assertAnswer(browser.get(PATH), Request.Method.GET, 401);

        assertAnswer(browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD), Request.Method.POST, 204);
        assertThat(browser.cookies.get("STAFF_SESSION")).isNotEqualTo(session);
        assertAnswer(browser.get(PATH), Request.Method.GET, 200);
    }

    @Test
    void aSessionIdPlantedBeforeTheLoginIsNotTheOneLoggedIn() throws Exception {
        Browser attacker = loggedIn();
        String known = attacker.cookies.get("STAFF_SESSION");

        for (String planted : new String[] {known, "0123456789ABCDEF0123456789ABCDEF"}) {
            Browser victim = new Browser(port);
            victim.get(PATH);
            victim.cookies.put("STAFF_SESSION", planted);
            assertAnswer(victim.logIn(TestAccount.USERNAME, TestAccount.PASSWORD), Request.Method.POST, 204);

            assertThat(victim.cookies.get("STAFF_SESSION")).isNotEqualTo(planted);
            Browser again = new Browser(port);
            again.cookies.put("STAFF_SESSION", planted);
            assertThat(again.get(PATH).statusCode()).isEqualTo(401);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "wrong-name|right", "ORNEK-KULLANICI|right", "ornek-kullanici |right", "ornek-kullanici|wrong-password",
            "wrong-name|wrong-password", "ornek-kullanici|right+x", "ornek-kullanici|long-turkish"})
    void everyWrongLoginGetsTheSame401AndNoSession(String attempt) throws Exception {
        String[] parts = attempt.split("\\|");
        String password = switch (parts[1]) {
            case "right" -> TestAccount.PASSWORD;
            // WHY: over 72 bytes, with the first 72 being the right password.
            case "right+x" -> TestAccount.PASSWORD + "x";
            case "long-turkish" -> "ş".repeat(100);
            default -> parts[1];
        };
        Browser browser = new Browser(port);
        browser.get(PATH);

        HttpResponse<String> response = browser.logIn(parts[0], password);

        assertAnswer(response, Request.Method.POST, 401);
        assertThat(response.body()).isEqualTo(
                "{\"detail\":\"Kullanıcı adı veya şifre hatalı.\",\"status\":401,\"title\":\"Giriş yapılamadı\"}");
        assertThat(browser.cookies).doesNotContainKey("STAFF_SESSION");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"username\":\"\",\"password\":\"secret-value\"}", "{\"username\":\"a\"",
            "{\"username\":\"a\",\"password\":\"secret-value\",\"extra\":1}",
            "{\"username\":12345,\"password\":\"secret-value\"}", "{\"username\":\"a\",\"password\":true}"})
    void aBodyThatIsNotTheContractsIsA400WithoutEchoingIt(String body, CapturedOutput output) throws Exception {
        Browser browser = new Browser(port);
        browser.get(PATH);

        HttpResponse<String> response = browser.send("POST", PATH, body);

        assertAnswer(response, Request.Method.POST, 400);
        assertThat(response.body()).doesNotContain("secret-value");
        assertThat(output).doesNotContain("secret-value");
    }

    @Test
    void theLogsNameTheEventsAndNothingAboutTheCaller(CapturedOutput output) throws Exception {
        Browser browser = new Browser(port).through("203.0.113.77");
        browser.get(PATH);
        browser.logIn("attempted-name", "attempted-password");
        browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);
        String session = browser.cookies.get("STAFF_SESSION");
        browser.send("DELETE", PATH, null);

        assertThat(output).contains("session.login_failed", "session.login_succeeded", "session.logged_out")
                .doesNotContain("attempted-name", "attempted-password", TestAccount.USERNAME, "test-only-password",
                        "203.0.113.77", session);
    }

    private Browser loggedIn() throws IOException, InterruptedException {
        Browser browser = new Browser(port);
        browser.get(PATH);
        browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);
        return browser;
    }

    private static void assertAnswer(HttpResponse<String> response, Request.Method method, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        CONTRACT.assertResponseMatches(PATH, method, response);
    }
}
