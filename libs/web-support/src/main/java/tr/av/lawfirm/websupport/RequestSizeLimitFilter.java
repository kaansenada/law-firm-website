package tr.av.lawfirm.websupport;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

// WHY: the body is read here, up to the limit, so nothing later can read or parse more, whatever its type or framing.
@Order(RequestSizeLimitFilter.ORDER)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    // WHY: the largest valid contact request is under 16 KB even with every character written as a six-byte escape.
    public static final int MAX_BODY_BYTES = 32 * 1024;
    // WHY: ahead of Spring's form filter and security chain, which would read a form body whole.
    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    static final String TITLE = "İstek çok büyük";
    static final String DETAIL = "Gönderilen istek izin verilen boyutu aşıyor. Lütfen kısaltıp tekrar deneyiniz.";

    private static final Logger log = LoggerFactory.getLogger(RequestSizeLimitFilter.class);

    private record Problem(String title, int status, String detail) {
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            refuseTooLarge(response);
            return;
        }
        byte[] body;
        try {
            body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        } catch (IOException ex) {
            // WHY: a broken or cut-off body is the caller's fault, not a server error.
            write(response, new Problem(ApiExceptionHandler.VALIDATION_TITLE, HttpServletResponse.SC_BAD_REQUEST,
                    ApiExceptionHandler.UNREADABLE_DETAIL));
            return;
        }
        if (body.length > MAX_BODY_BYTES) {
            refuseTooLarge(response);
            return;
        }
        chain.doFilter(new BufferedBody(request, body), response);
    }

    private static void refuseTooLarge(HttpServletResponse response) throws IOException {
        log.info("request.body_too_large");
        write(response, new Problem(TITLE, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, DETAIL));
    }

    // WHY: this answers ahead of the filters that set these headers, so it sets them itself.
    private static void write(HttpServletResponse response, Problem problem) throws IOException {
        response.setStatus(problem.status());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getOutputStream().write(JsonMapper.shared().writeValueAsBytes(problem));
    }

    private static final class BufferedBody extends HttpServletRequestWrapper {

        private final ServletInputStream stream;

        private BufferedBody(HttpServletRequest request, byte[] body) {
            super(request);
            ByteArrayInputStream bytes = new ByteArrayInputStream(body);
            this.stream = new ServletInputStream() {
                @Override
                public int read() {
                    return bytes.read();
                }

                @Override
                public int read(byte[] target, int offset, int length) {
                    return bytes.read(target, offset, length);
                }

                @Override
                public boolean isFinished() {
                    return bytes.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("the body is already read");
                }
            };
        }

        @Override
        public ServletInputStream getInputStream() {
            return stream;
        }

        @Override
        public BufferedReader getReader() {
            Charset charset = Charset.forName(
                    Objects.requireNonNullElse(getCharacterEncoding(), StandardCharsets.UTF_8.name()));
            return new BufferedReader(new InputStreamReader(stream, charset));
        }
    }
}
