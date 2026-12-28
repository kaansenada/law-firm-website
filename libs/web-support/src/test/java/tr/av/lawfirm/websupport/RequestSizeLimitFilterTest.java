package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.tomcat.connection-timeout=1s")
@ExtendWith(OutputCaptureExtension.class)
@Import({RequestSizeLimitFilter.class, RequestSizeLimitFilterTest.LengthController.class})
class RequestSizeLimitFilterTest {

    private static final String PATH = "/api/test/length";
    private static final int LIMIT = RequestSizeLimitFilter.MAX_BODY_BYTES;
    private static final String JSON = "application/json";
    private static final String FORM = "application/x-www-form-urlencoded";

    @LocalServerPort
    private int port;

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void aBodyExactlyAtTheLimitArrivesWhole(boolean chunked) throws Exception {
        HttpResponse<String> response = send(LIMIT, chunked);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo(String.valueOf(LIMIT));
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void oneByteOverTheLimitIsATurkish413(boolean chunked) throws Exception {
        HttpResponse<String> response = send(LIMIT + 1, chunked);

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        assertThat(response.headers().allValues("Cache-Control")).containsExactly("no-store");
        assertThat(response.body()).isEqualTo("{\"title\":\"" + RequestSizeLimitFilter.TITLE
                + "\",\"status\":413,\"detail\":\"" + RequestSizeLimitFilter.DETAIL + "\"}");
    }

    @Test
    void aDeclaredLengthOverTheLimitIsRefusedBeforeAnyOfTheBodyArrives() throws IOException {
        assertThat(statusLine("POST", JSON, "Content-Length: " + (LIMIT + 1), "")).contains("413");
    }

    // WHY: PUT with a form type, because Spring's own form filter would otherwise read the whole body first.
    @ParameterizedTest
    @CsvSource({"POST, " + JSON, "PUT, " + FORM})
    void aChunkedBodyIsRefusedAsSoonAsItPassesTheLimit(String method, String type) throws IOException {
        String unfinished = Integer.toHexString(LIMIT + 1) + "\r\n" + "x".repeat(LIMIT + 1) + "\r\n";

        assertThat(statusLine(method, type, "Transfer-Encoding: chunked", unfinished)).contains("413");
    }

    @ParameterizedTest
    @CsvSource({"Transfer-Encoding: chunked, not-a-size", "Content-Length: 10, stalled"})
    void aBrokenOrStalledBodyIsATurkish400WithoutAnErrorInTheLog(String framing, String body, CapturedOutput output)
            throws IOException {
        try (Socket socket = open("POST", JSON, framing, body + "\r\n")) {
            String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

            assertThat(response).startsWith("HTTP/1.1 400")
                    .containsOnlyOnce("Cache-Control: no-store")
                    .contains("Content-Type: application/problem+json")
                    .contains("{\"title\":\"" + ApiExceptionHandler.VALIDATION_TITLE
                            + "\",\"status\":400,\"detail\":\"" + ApiExceptionHandler.UNREADABLE_DETAIL + "\"}");
            assertThat(output).doesNotContain("sendError");
        }
    }

    private HttpResponse<String> send(int length, boolean chunked) throws IOException, InterruptedException {
        byte[] body = "x".repeat(length).getBytes(StandardCharsets.US_ASCII);
        HttpRequest.BodyPublisher publisher = chunked
                ? HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body))
                : HttpRequest.BodyPublishers.ofByteArray(body);
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PATH))
                .header("Content-Type", JSON).POST(publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    // WHY: a raw socket, so the request can stay unfinished; the read times out if the server waits for the rest.
    private Socket open(String method, String type, String framing, String body) throws IOException {
        Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
        socket.setSoTimeout(3000);
        socket.getOutputStream().write((method + " " + PATH + " HTTP/1.1\r\nHost: localhost\r\nContent-Type: " + type
                + "\r\n" + framing + "\r\n\r\n" + body).getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().flush();
        return socket;
    }

    private String statusLine(String method, String type, String framing, String body) throws IOException {
        try (Socket socket = open(method, type, framing, body)) {
            StringBuilder line = new StringBuilder();
            for (int next = socket.getInputStream().read(); next >= 0 && next != '\n';
                    next = socket.getInputStream().read()) {
                line.append((char) next);
            }
            return line.toString();
        }
    }

    @RestController
    static class LengthController {

        @RequestMapping(path = PATH, method = {RequestMethod.POST, RequestMethod.PUT})
        String length(@RequestBody byte[] body) {
            return String.valueOf(body.length);
        }
    }
}
