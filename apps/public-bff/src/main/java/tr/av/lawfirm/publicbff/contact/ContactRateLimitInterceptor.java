package tr.av.lawfirm.publicbff.contact;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;

// WHY: getRemoteAddr() is a safe key: the RemoteIpValve takes the rightmost X-Forwarded-For entry that is not a trusted proxy, so a client cannot pick its bucket.
class ContactRateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ContactRateLimitInterceptor.class);

    private final ContactRateLimiter limiter;

    ContactRateLimitInterceptor(ContactRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        OptionalLong retryAfter = limiter.tryAcquire(request.getRemoteAddr());
        if (retryAfter.isPresent()) {
            // WHY: no IP address in the log; it is personal data under KVKK.
            log.info("contact_request.rate_limited retry_after_s={}", retryAfter.getAsLong());
            throw new RateLimitExceededException(retryAfter.getAsLong());
        }
        return true;
    }
}
