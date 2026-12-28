package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactServiceConnectionTest {

    private static final String TOKEN = "test-only-token-0123456789abcdefghij";

    private static final String STALLED_ANSWER = "HTTP/1.1 200 OK\r\nContent-Length: 500\r\n\r\n{";
    private static final Duration AT_ONCE = Duration.ofSeconds(2);

    private static StubContactService stub;

    @BeforeAll
    static void start() throws IOException {
        stub = new StubContactService();
    }

    @AfterAll
    static void stop() throws IOException {
        stub.close();
    }

    @Test
    void itUsesHttp11WithShortTimeoutsAndNoRedirectsOrProxy() {
        ContactServiceConnection connection = connectionTo(stub.url());

        assertThat(connection.http.version()).isEqualTo(HttpClient.Version.HTTP_1_1);
        assertThat(connection.http.followRedirects()).isEqualTo(HttpClient.Redirect.NEVER);
        assertThat(connection.http.connectTimeout()).contains(Duration.ofSeconds(1));
        assertThat(connection.http.proxy()).contains(HttpClient.Builder.NO_PROXY);
        assertThat(connection.request("/contact-requests").build().timeout()).contains(Duration.ofSeconds(5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT"})
    void theCallCarriesTheTokenAndAnswersWithTheStatus(String method) throws ContactServiceConnection.Failed {
        stub.answer(302, "Location: " + stub.url() + "/elsewhere\r\n", "");
        ContactServiceConnection connection = connectionTo(stub.url());
        HttpRequest call = connection.request("/contact-requests/1")
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        assertThat(connection.statusOf(call, type -> { })).isEqualTo(302);

        assertThat(stub.received).singleElement().satisfies(request -> assertThat(request.head())
                .startsWith(method + " /contact-requests/1 HTTP/1.1")
                .contains("Authorization: Bearer " + TOKEN));
    }

    // WHY: the client fails on this header every time, while on a broken body it fails only now and then.
    @Test
    void aStatusThatArrivedCountsEvenWhenTheClientFailsOnTheRest() throws ContactServiceConnection.Failed {
        stub.answerRaw("HTTP/1.1 201 Created\r\nContent-Length: abc\r\n\r\n", false);
        ContactServiceConnection connection = connectionTo(stub.url());
        HttpRequest call = connection.request("/contact-requests").POST(HttpRequest.BodyPublishers.noBody()).build();
        List<String> bodyFailures = new ArrayList<>();

        assertThat(connection.statusOf(call, bodyFailures::add)).isEqualTo(201);

        assertThat(bodyFailures).singleElement().asString().startsWith("java.lang.IllegalArgumentException");
        assertThat(stub.received).hasSize(1);
    }

    @Test
    void aDroppedPostIsReportedByTypeAndNotRepeated() {
        stub.answerRaw("", false);

        assertFails(stub.url(), "java.io.IOException");

        assertThat(stub.received).hasSize(1);
    }

    @Test
    void aServiceThatIsDownIsReportedByType() throws IOException {
        String closed;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closed = "http://127.0.0.1:" + socket.getLocalPort();
        }

        assertFails(closed, "java.net.ConnectException");
    }

    @Test
    void readingGivesTheStatusAndTheWholeBody() throws ContactServiceConnection.Failed {
        stub.answer(200, "", "ş".repeat(1000));
        ContactServiceConnection connection = connectionTo(stub.url());

        ContactServiceConnection.Answer answer = connection.read(connection.request("/contact-requests").build());

        assertThat(answer.status()).isEqualTo(200);
        assertThat(new String(answer.body(), StandardCharsets.UTF_8)).isEqualTo("ş".repeat(1000));
    }

    @Test
    void aBodyThatStallsFailsAfterTheReadTimeoutAndClosesTheConnection() {
        stub.answerRaw(STALLED_ANSWER, true);

        long started = System.nanoTime();
        assertReadFails("java.util.concurrent.TimeoutException");

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isBetween(
                ContactServiceConnection.READ_TIMEOUT.minusMillis(200), ContactServiceConnection.READ_TIMEOUT.plusSeconds(3));
        assertThat(stub.hungUp()).succeedsWithin(AT_ONCE);
    }

    @Test
    void anInterruptedReadFailsAtOnceKeepsTheInterruptAndClosesTheConnection() throws Exception {
        stub.answerRaw(STALLED_ANSWER, true);
        FutureTask<Boolean> read = new FutureTask<>(() -> {
            assertReadFails("java.lang.InterruptedException");
            return Thread.currentThread().isInterrupted();
        });
        // WHY: its own thread, so the interrupt flag cannot leak into other tests.
        Thread caller = Thread.ofVirtual().start(read);
        assertThat(stub.replied()).succeedsWithin(AT_ONCE);

        caller.interrupt();

        assertThat(read.get(AT_ONCE.toMillis(), TimeUnit.MILLISECONDS)).isTrue();
        assertThat(stub.hungUp()).succeedsWithin(AT_ONCE);
    }

    @Test
    void aBodyThatIsCutOffFails() {
        stub.answerRaw(STALLED_ANSWER, false);

        assertReadFails("java.io.IOException");
    }

    @Test
    void aBodyOverTheLimitFails() {
        stub.answer(200, "", "x".repeat(ContactServiceConnection.MAX_BODY_BYTES + 1));

        assertReadFails("java.io.UncheckedIOException");
    }

    private static void assertReadFails(String type) {
        ContactServiceConnection connection = connectionTo(stub.url());
        HttpRequest call = connection.request("/contact-requests").build();

        assertThatThrownBy(() -> connection.read(call))
                .isInstanceOfSatisfying(ContactServiceConnection.Failed.class,
                        failed -> assertThat(failed.type()).startsWith(type))
                .hasNoCause();
    }

    private static void assertFails(String url, String type) {
        ContactServiceConnection connection = connectionTo(url);
        HttpRequest call = connection.request("/contact-requests").POST(HttpRequest.BodyPublishers.noBody()).build();
        List<String> closeFailures = new ArrayList<>();

        assertThatThrownBy(() -> connection.statusOf(call, closeFailures::add))
                .isInstanceOfSatisfying(ContactServiceConnection.Failed.class,
                        failed -> assertThat(failed.type()).startsWith(type))
                .hasMessageNotContaining(TOKEN)
                .hasNoCause();
    }

    private static ContactServiceConnection connectionTo(String url) {
        return new ContactServiceConnection(url, TOKEN);
    }
}
