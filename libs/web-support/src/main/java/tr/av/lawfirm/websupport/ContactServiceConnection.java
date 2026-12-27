package tr.av.lawfirm.websupport;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;

// WHY: nothing here retries, and the JDK client repeats only a GET: a repeated submit could store a request twice.
public final class ContactServiceConnection {

    public static final String URL_PATTERN = "^https?://[A-Za-z0-9.\\-]+(:\\d{1,5})?$";
    public static final String URL_MESSAGE = "CONTACT_SERVICE_URL must look like http://contact-service:8082";

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);
    // WHY: below the 15 s the public site waits, so the visitor still gets the error message.
    public static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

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
    public int statusOf(HttpRequest call, Consumer<String> bodyCloseFailed) throws Failed {
        try {
            HttpResponse<InputStream> response = http.send(call, HttpResponse.BodyHandlers.ofInputStream());
            discard(response.body(), bodyCloseFailed);
            return response.statusCode();
        } catch (IOException ex) {
            throw new Failed(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new Failed(ex);
        }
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

        private Failed(Exception cause) {
            super(ExceptionTypes.chain(cause));
        }

        public String type() {
            return getMessage();
        }
    }
}
