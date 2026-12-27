package tr.av.lawfirm.staffbff;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

// WHY: does what the page must do: keeps the cookies and copies the CSRF cookie into the header before each change.
class Browser {

    final Map<String, String> cookies = new LinkedHashMap<>();

    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;
    private final Map<String, String> headers = new LinkedHashMap<>();

    Browser(int port) {
        this.base = "http://127.0.0.1:" + port;
    }

    Browser through(String forwardedFor) {
        return with("X-Forwarded-For", forwardedFor);
    }

    // WHY: sent with every request from now on; a content type given here replaces the JSON one.
    Browser with(String name, String value) {
        headers.put(name, value);
        return this;
    }

    HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send("GET", path, null);
    }

    HttpResponse<String> logIn(String username, String password) throws IOException, InterruptedException {
        return send("POST", "/api/v1/session",
                JsonMapper.shared().writeValueAsString(Map.of("username", username, "password", password)));
    }

    HttpResponse<String> send(String method, String path, String body) throws IOException, InterruptedException {
        String token = "GET".equals(method) ? null : cookies.get("XSRF-TOKEN");
        return send(method, path, body, token);
    }

    HttpResponse<String> sendWithToken(String method, String path, String token)
            throws IOException, InterruptedException {
        return send(method, path, null, token);
    }

    private HttpResponse<String> send(String method, String path, String body, String token)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(request::header);
        if (body != null && !headers.containsKey("Content-Type")) {
            request.header("Content-Type", "application/json");
        }
        if (!cookies.isEmpty()) {
            request.header("Cookie", cookies.entrySet().stream()
                    .map(cookie -> cookie.getKey() + "=" + cookie.getValue())
                    .collect(Collectors.joining("; ")));
        }
        if (token != null) {
            request.header("X-XSRF-TOKEN", token);
        }
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        for (String cookie : response.headers().allValues("Set-Cookie")) {
            String[] pair = cookie.split(";")[0].split("=", 2);
            cookies.put(pair[0], pair[1]);
        }
        return response;
    }
}
