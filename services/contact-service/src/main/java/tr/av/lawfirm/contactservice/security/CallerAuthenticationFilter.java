package tr.av.lawfirm.contactservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tr.av.lawfirm.contactservice.common.properties.CallerTokenProperties;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;

// WHY: a filter, so that unknown paths are refused too, before anything looks for a handler.
// WHY: ahead of the size limit, so a stranger gets 401 without the body being read.
@Order(RequestSizeLimitFilter.ORDER - 1)
@Component
@EnableConfigurationProperties(CallerTokenProperties.class)
public class CallerAuthenticationFilter extends OncePerRequestFilter {

    static final String HEALTH_PATH = "/actuator/health";
    static final String CALLER_ATTRIBUTE = Caller.class.getName();

    private static final Logger log = LoggerFactory.getLogger(CallerAuthenticationFilter.class);
    private static final String SCHEME = "Bearer ";

    private final byte[] publicDigest;
    private final byte[] staffDigest;

    public CallerAuthenticationFilter(CallerTokenProperties tokens) {
        this.publicDigest = digest(tokens.publicToken());
        this.staffDigest = digest(tokens.staffToken());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return HEALTH_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        Caller caller = callerOf(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (caller == null) {
            refuse(response);
            return;
        }
        request.setAttribute(CALLER_ATTRIBUTE, caller);
        chain.doFilter(request, response);
    }

    private Caller callerOf(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            return null;
        }
        byte[] sent = digest(authorization.substring(SCHEME.length()));
        // WHY: both are always compared, and as equal-length digests, so the time taken tells nothing about a token.
        boolean isPublic = MessageDigest.isEqual(sent, publicDigest);
        boolean isStaff = MessageDigest.isEqual(sent, staffDigest);
        if (isPublic) {
            return Caller.PUBLIC_BFF;
        }
        return isStaff ? Caller.STAFF_BFF : null;
    }

    private static void refuse(HttpServletResponse response) throws IOException {
        log.warn("caller.unauthenticated");
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, SCHEME.strip());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"title\":\"Unauthorized\",\"status\":401}");
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
