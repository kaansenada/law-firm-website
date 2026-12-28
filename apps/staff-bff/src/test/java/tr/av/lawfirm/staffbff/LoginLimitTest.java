package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import java.io.IOException;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tr.av.lawfirm.websupport.ContractValidator;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;

// WHY: the default limit and trusted proxies, under which this test is the proxy and names each client itself.
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LoginLimitTest {

    private static final ContractValidator CONTRACT = new ContractValidator("staff-bff.yaml");
    private static final String PATH = "/api/v1/session";

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void account(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
    }

    @Test
    void theSixthAttemptIsRefusedWhateverTheFirstFiveWere(CapturedOutput output) throws Exception {
        Browser browser = client("203.0.113.1");
        assertThat(browser.logIn("someone", "wrong").statusCode()).isEqualTo(401);
        assertThat(browser.send("POST", PATH, "{}").statusCode()).isEqualTo(400);
        assertThat(browser.send("POST", PATH, "not json").statusCode()).isEqualTo(400);
        HttpResponse<String> unsupported = browser.with("Content-Type", "text/plain").send("POST", PATH, "text");
        assertThat(unsupported.statusCode()).isEqualTo(415);
        assertThat(unsupported.body()).contains("\"title\":\"Desteklenmeyen içerik türü\"");
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, unsupported);
        browser.with("Content-Type", "application/json");
        assertThat(browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD).statusCode()).isEqualTo(204);

        HttpResponse<String> refused = browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(Long.parseLong(refused.headers().firstValue("Retry-After").orElseThrow())).isBetween(1L, 120L);
        assertThat(refused.body()).contains("\"title\":\"Çok fazla istek\"",
                "Kısa sürede çok fazla giriş denemesi yapıldı. Lütfen bir süre sonra tekrar deneyiniz.");
        assertThat(refused.headers().allValues("Cache-Control")).containsExactly("no-store");
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, refused);
        assertThat(output).contains("session.login_rate_limited retry_after_s=").doesNotContain("203.0.113.1");

        assertThat(browser.get(PATH).statusCode()).as("asking for the session is not limited").isEqualTo(200);
        assertThat(browser.send("DELETE", PATH, null).statusCode()).as("nor is logging out").isEqualTo(204);
    }

    @Test
    void eachClientBehindATrustedProxyHasItsOwnLimit() throws Exception {
        Browser first = client("203.0.113.2");
        for (int attempt = 0; attempt < 5; attempt++) {
            first.logIn("someone", "wrong");
        }
        assertThat(first.logIn("someone", "wrong").statusCode()).isEqualTo(429);

        assertThat(client("203.0.113.3").logIn("someone", "wrong").statusCode()).isEqualTo(401);
        assertThat(client("198.51.100.9, 203.0.113.2").logIn("someone", "wrong").statusCode())
                .as("a made-up first entry does not give a new limit").isEqualTo(429);
    }

    @Test
    void anAttemptRefusedForItsCsrfTokenIsNotCounted() throws Exception {
        Browser browser = client("203.0.113.4");
        for (int attempt = 0; attempt < 6; attempt++) {
            assertThat(browser.sendWithToken("POST", PATH, "not-the-cookie").statusCode()).isEqualTo(403);
        }

        assertThat(browser.logIn("someone", "wrong").statusCode()).isEqualTo(401);
    }

    @Test
    void anOversizedLoginIsA413ThatIsNotCountedAndNotLogged(CapturedOutput output) throws Exception {
        Browser browser = client("203.0.113.5");
        String oversized = "{\"username\":\"gizli-ad\",\"password\":\""
                + "x".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES) + "\"}";
        for (int attempt = 0; attempt < 6; attempt++) {
            HttpResponse<String> response = browser.send("POST", PATH, oversized);

            assertThat(response.statusCode()).isEqualTo(413);
            assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
            CONTRACT.assertResponseMatches(PATH, Request.Method.POST, response);
        }

        assertThat(browser.logIn("someone", "wrong").statusCode()).isEqualTo(401);
        assertThat(output).doesNotContain("gizli-ad", "xxxxxxxxxx" + "xxxxxxxxxx\"");
    }

    @Test
    void anOversizedFormWithoutATokenIsRefusedBeforeTheTokenCheckReadsIt() throws Exception {
        Browser browser = client("203.0.113.6").with("Content-Type", "application/x-www-form-urlencoded");

        HttpResponse<String> response = browser.send("POST", PATH,
                "a=" + "x".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES));

        assertThat(response.statusCode()).isEqualTo(413);
    }

    private Browser client(String forwardedFor) throws IOException, InterruptedException {
        Browser browser = new Browser(port).through(forwardedFor);
        browser.get(PATH);
        return browser;
    }
}
