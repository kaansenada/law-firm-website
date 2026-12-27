package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atlassian.oai.validator.model.SimpleRequest;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.publicbff.common.properties.ContactServiceProperties;
import tr.av.lawfirm.websupport.ContractValidator;

@ExtendWith(OutputCaptureExtension.class)
class ContactServiceClientTest {

    private static final String TOKEN = "test-only-public-token-0123456789abcdef";

    private static StubContactService stub;
    private static ContactServiceClient client;

    @BeforeAll
    static void start() throws IOException {
        stub = new StubContactService();
        client = clientFor(stub.url());
    }

    @AfterAll
    static void stop() throws IOException {
        stub.close();
    }

    @Test
    void theCallFollowsTheContactServiceContract() {
        stub.answer(201, "Content-Type: application/json\r\n", "{\"id\":\"1\"}");

        client.submit(ContactServiceTest.valid());

        assertThat(stub.received).singleElement().satisfies(request -> {
            assertThat(request.head()).startsWith("POST /contact-requests HTTP/1.1")
                    .contains("Authorization: Bearer " + TOKEN, "Content-Type: application/json")
                    .doesNotContain("Upgrade");
            assertThat(request.body()).doesNotContain("website");
            new ContractValidator("contact-service.yaml").assertRequestMatches(
                    SimpleRequest.Builder.post("/contact-requests")
                            .withHeader("Authorization", "Bearer " + TOKEN)
                            .withContentType("application/json")
                            .withBody(request.body())
                            .build());
        });
    }

    // WHY: each of these has stored the request, so reporting a failure would make the visitor send it again.
    @ParameterizedTest
    @ValueSource(strings = {
            "HTTP/1.1 201 Created\r\nContent-Length: 500\r\n\r\n{\"id",
            "HTTP/1.1 201 Created\r\nContent-Length: 3\r\n\r\n%%%",
            "HTTP/1.1 201 Created\r\nTransfer-Encoding: chunked\r\n\r\nnot-a-chunk\r\n"})
    void a201CountsAsSuccessEvenWithAnUnreadableBody(String reply) {
        stub.answerRaw(reply, false);

        assertThatCode(() -> client.submit(ContactServiceTest.valid())).doesNotThrowAnyException();
        assertThat(stub.received).hasSize(1);
    }

    @Test
    void a201WhoseBodyNeverArrivesDoesNotKeepTheVisitorWaiting() {
        stub.answerRaw("HTTP/1.1 201 Created\r\nContent-Length: 500\r\n\r\n", true);

        long started = System.nanoTime();
        client.submit(ContactServiceTest.valid());

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void a409IsAnOutdatedNotice() {
        stub.answer(409, "", "");

        assertThatThrownBy(() -> client.submit(ContactServiceTest.valid()))
                .isInstanceOf(NoticeVersionMismatchException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 202, 204, 301, 307, 400, 401, 403, 404, 408, 500, 502, 503})
    void anyOtherAnswerIsAFailureAfterExactlyOneRequest(int status, CapturedOutput output) {
        stub.answer(status, "Location: " + stub.url() + "/contact-requests\r\nRetry-After: 0\r\n",
                // WHY: HTTP forbids a body on a 204, and the client would fail on one for the wrong reason.
                status == 204 ? "" : "echo of ayse.test@example.com " + TOKEN);

        assertThatThrownBy(() -> client.submit(ContactServiceTest.valid()))
                .isInstanceOf(ContactNotForwardedException.class);

        assertThat(stub.received).hasSize(1);
        assertThat(output).contains("contact_request.forward_failed status=" + status)
                .doesNotContain("echo of", TOKEN);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void aConnectionDroppedAfterTheRequestIsNeverRepeated(CapturedOutput output) {
        stub.answerRaw("", false);

        assertThatThrownBy(() -> client.submit(ContactServiceTest.valid()))
                .isInstanceOf(ContactNotForwardedException.class);

        assertThat(stub.received).hasSize(1);
        assertThat(output).contains("contact_request.forward_failed type=java.io.IOException").doesNotContain(TOKEN);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void aSlowAnswerFailsAfterTheReadTimeoutAndIsNotRepeated(CapturedOutput output) {
        stub.answerRaw("", true);

        long started = System.nanoTime();
        assertThatThrownBy(() -> client.submit(ContactServiceTest.valid()))
                .isInstanceOf(ContactNotForwardedException.class);

        assertThat(Duration.ofNanos(System.nanoTime() - started))
                .isBetween(ContactServiceClient.READ_TIMEOUT.minusMillis(200), ContactServiceClient.READ_TIMEOUT.plusSeconds(3));
        assertThat(stub.received).hasSize(1);
        assertThat(output).contains("contact_request.forward_failed type=java.net.http.HttpTimeoutException");
    }

    @Test
    void aServiceThatIsDownIsAFailure(CapturedOutput output) throws IOException {
        String closed;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closed = "http://127.0.0.1:" + socket.getLocalPort();
        }

        assertThatThrownBy(() -> clientFor(closed).submit(ContactServiceTest.valid()))
                .isInstanceOf(ContactNotForwardedException.class);

        assertThat(output).contains("contact_request.forward_failed type=java.net.ConnectException").doesNotContain(TOKEN);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void itUsesHttp11WithAShortConnectTimeoutAndNoRedirects() {
        assertThat(client.http.version()).isEqualTo(HttpClient.Version.HTTP_1_1);
        assertThat(client.http.followRedirects()).isEqualTo(HttpClient.Redirect.NEVER);
        assertThat(client.http.connectTimeout()).contains(Duration.ofSeconds(1));
        assertThat(ContactServiceClient.READ_TIMEOUT).isEqualTo(Duration.ofSeconds(5));
    }

    private static ContactServiceClient clientFor(String url) {
        return new ContactServiceClient(new ContactServiceProperties(url, TOKEN), JsonMapper.builder().build());
    }
}
