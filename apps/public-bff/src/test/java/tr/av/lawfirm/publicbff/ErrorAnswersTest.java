package tr.av.lawfirm.publicbff;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

// WHY: real HTTP, because MockMvc does not do the container's error dispatch.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"OFFICE_NAME=Örnek Hukuk Bürosu", "OFFICE_ADDRESS=Örnek Mah. No:1, İstanbul"})
@Import(ErrorAnswersTest.SendErrorRoute.class)
class ErrorAnswersTest {

    private static final String NOT_FOUND = """
            {"detail":"İstenen adres bulunamadı.","status":404,"title":"Adres bulunamadı"}""";
    private static final String NOT_ALLOWED = """
            {"detail":"Bu adres, kullanılan istek yöntemini desteklemiyor.","status":405,"title":"İşlem desteklenmiyor"}""";

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @TestConfiguration(proxyBeanMethods = false)
    @RestController
    static class SendErrorRoute {

        @GetMapping("/api/v1/test-send-error/{status}")
        void sendError(@PathVariable int status, HttpServletResponse response) throws IOException {
            response.sendError(status, "test only detail");
        }
    }

    @ParameterizedTest
    @CsvSource({"GET, /api/v1/nothing", "POST, /nothing", "GET, /actuator/env", "GET, /error"})
    void anUnknownPathIsATurkish404(String method, String path) throws Exception {
        assertProblem(send(method, path, "application/json"), 404, NOT_FOUND);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "GET | /api/v1/contact-requests | POST", "DELETE | /api/v1/office | GET", "PUT | /api/v1/reviews | GET"})
    void aWrongMethodIsATurkish405ThatKeepsAllow(String method, String path, String allowed) throws Exception {
        HttpResponse<String> response = send(method, path, "application/json");

        assertProblem(response, 405, NOT_ALLOWED);
        assertThat(response.headers().allValues("Allow")).singleElement().asString().contains(allowed);
    }

    @ParameterizedTest
    @CsvSource({"/api/v1/office", "/api/v1/reviews"})
    void aCallerThatRefusesJsonStillGetsAProblem406(String path) throws Exception {
        assertProblem(send("GET", path, "application/xml"), 406, """
                {"detail":"Yanıt yalnızca JSON biçiminde verilebilir.","status":406,"title":"Yanıt biçimi desteklenmiyor"}""");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "400 | İstek işlenemedi. Lütfen gönderdiğiniz bilgileri kontrol ediniz. | Geçersiz istek",
            "418 | İsteğiniz işlenemedi. Lütfen kontrol edip tekrar deneyiniz. | İstek karşılanamadı",
            "503 | Lütfen daha sonra tekrar deneyin. | Beklenmeyen bir hata oluştu"})
    void anErrorTheContainerRendersIsTurkishForAnyStatus(int status, String detail, String title) throws Exception {
        assertProblem(send("GET", "/api/v1/test-send-error/" + status, "text/html"), status,
                "{\"detail\":\"" + detail + "\",\"status\":" + status + ",\"title\":\"" + title + "\"}");
    }

    private HttpResponse<String> send(String method, String path, String accept)
            throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .header("Accept", accept)
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertProblem(HttpResponse<String> response, int status, String body) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().allValues("Content-Type")).containsExactly("application/problem+json");
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        assertThat(response.body()).isEqualTo(body);
    }
}
