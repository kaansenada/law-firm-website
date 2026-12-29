package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// WHY: real HTTP, because MockMvc does not do the container's error dispatch.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "staff.login.rate-limit=1000/1m")
class ErrorAnswersTest {

    private static final String NOT_FOUND = """
            {"detail":"İstenen adres bulunamadı.","status":404,"title":"Adres bulunamadı"}""";

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void account(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/messages;x", "GET, //api/v1/session", "POST, /api/v1/session;jsessionid=1",
            "PUT, /api/v1//messages", "DELETE, /api/v1/session;x"})
    void anAddressTheFirewallRefusesIsATurkish400(String method, String path) throws Exception {
        assertProblem(new Browser(port).send(method, path, null), 400, """
                {"detail":"İstek işlenemedi. Lütfen gönderdiğiniz bilgileri kontrol ediniz.","status":400,"title":"Geçersiz istek"}""");
    }

    @ParameterizedTest
    @CsvSource({"/api/v1/unknown", "/api/v1/messages/0123456789abcdef01234567/unknown", "/"})
    void anUnknownPathHasItsOwnTextNotTheMissingMessage(String path) throws Exception {
        assertProblem(loggedIn().get(path), 404, NOT_FOUND);
    }

    @Test
    void aWrongMethodIsATurkish405ThatKeepsAllow() throws Exception {
        HttpResponse<String> response = loggedIn().send("POST", "/api/v1/messages", "{}");

        assertProblem(response, 405, """
                {"detail":"Bu adres, kullanılan istek yöntemini desteklemiyor.","status":405,"title":"İşlem desteklenmiyor"}""");
        assertThat(response.headers().allValues("Allow")).containsExactly("GET");
    }

    @Test
    void aCallerThatRefusesJsonStillGetsAProblem406() throws Exception {
        assertProblem(loggedIn().with("Accept", "application/xml").get("/api/v1/session"), 406, """
                {"detail":"Yanıt yalnızca JSON biçiminde verilebilir.","status":406,"title":"Yanıt biçimi desteklenmiyor"}""");
    }

    private Browser loggedIn() throws Exception {
        Browser browser = new Browser(port);
        browser.get("/api/v1/session");
        browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD);
        return browser;
    }

    private static void assertProblem(HttpResponse<String> response, int status, String body) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().allValues("Content-Type")).containsExactly("application/problem+json");
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        assertThat(response.body()).isEqualTo(body);
    }
}
