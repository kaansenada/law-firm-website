package tr.av.lawfirm.websupport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;

// WHY: nothing here retries, and the JDK client repeats only a GET: a repeated submit could store a request twice.
public final class ContactServiceConnection {

    private static final String URL_PATTERN = "^https?://[A-Za-z0-9.\\-]+(:\\d{1,5})?$";
    public static final String URL_MESSAGE = "CONTACT_SERVICE_URL must look like http://contact-service:8082";

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);
    // WHY: below the 15 s the public site waits, so the visitor still gets the error message.
    public static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    // WHY: a full page is 20 messages of at most about 2600 characters each, at most 6 bytes a character in JSON: below 320 KiB.
    static final int MAX_BODY_BYTES = 1024 * 1024;

    public record Answer(int status, byte[] body) {
    }

    // WHY: the JDK client, because HttpURLConnection silently repeats a failed POST.
    final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(CONNECT_TIMEOUT)
            // WHY: an internal call, so the token and the message must not pass through a proxy.
            .proxy(HttpClient.Builder.NO_PROXY)
            .build();

    private final String baseUrl;
    private final String authorization;

    public static boolean isValidUrl(String url) {
        return url != null && url.matches(URL_PATTERN);
    }

    public ContactServiceConnection(String baseUrl, String token) {
        this.baseUrl = baseUrl;
        this.authorization = "Bearer " + token;
    }

    public HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(READ_TIMEOUT)
                .header(HttpHeaders.AUTHORIZATION, authorization);
    }

    // WHY: the status alone says what the service did; reading the body could turn a stored request into a failure.
    public int statusOf(HttpRequest call, Consumer<String> bodyFailed) throws Failed {
        AtomicReference<Integer> arrived = new AtomicReference<>();
        try {
            HttpResponse<InputStream> response = http.send(call, head -> {
                arrived.set(head.statusCode());
                return HttpResponse.BodySubscribers.ofInputStream();
            });
            discard(response.body(), bodyFailed);
            return response.statusCode();
        // WHY: the client can fail on a broken answer after its status arrived, and reports a bad Content-Length as an illegal argument.
        } catch (IOException | IllegalArgumentException ex) {
            if (arrived.get() == null) {
                throw new Failed(ex);
            }
            bodyFailed.accept(ExceptionTypes.chain(ex));
            return arrived.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new Failed(ex);
        }
    }

    // WHY: the request's timeout ends when the headers arrive, so the deadline for the whole answer is set here.
    public Answer read(HttpRequest call) throws Failed {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        CompletableFuture<HttpResponse<Void>> pending = http.sendAsync(call,
                HttpResponse.BodyHandlers.ofByteArrayConsumer(part -> part.ifPresent(bytes -> keep(body, bytes))));
        try {
            HttpResponse<Void> response = pending.get(READ_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            return new Answer(response.statusCode(), body.toByteArray());
        } catch (ExecutionException ex) {
            throw new Failed(ex.getCause());
        } catch (TimeoutException ex) {
            pending.cancel(true);
            throw new Failed(ex);
        } catch (InterruptedException ex) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new Failed(ex);
        }
    }

    private static void keep(ByteArrayOutputStream body, byte[] part) {
        if (body.size() + part.length > MAX_BODY_BYTES) {
            throw new UncheckedIOException(new IOException("answer too large"));
        }
        body.writeBytes(part);
    }

    private static void discard(InputStream body, Consumer<String> closeFailed) {
        try {
            body.close();
        } catch (IOException ex) {
            // WHY: the status has already arrived, so this cannot change the outcome.
            closeFailed.accept(ExceptionTypes.chain(ex));
        }
    }

    // WHY: only the types are kept, because an exception message may quote personal data or the token.
    public static final class Failed extends Exception {

        private Failed(Throwable cause) {
            super(ExceptionTypes.chain(cause));
        }

        public String type() {
            return getMessage();
        }
    }
}
