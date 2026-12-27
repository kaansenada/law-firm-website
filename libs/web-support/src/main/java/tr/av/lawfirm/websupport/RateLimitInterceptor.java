package tr.av.lawfirm.websupport;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.OptionalLong;
import org.springframework.web.servlet.HandlerInterceptor;

// WHY: getRemoteAddr() is a safe key: the RemoteIpValve takes the rightmost X-Forwarded-For entry that is not a trusted proxy, so a client cannot pick its bucket.
public abstract class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter limiter;

    protected RateLimitInterceptor(RateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        OptionalLong retryAfter = limiter.tryAcquire(request.getRemoteAddr());
        if (retryAfter.isPresent()) {
            throw refusal(retryAfter.getAsLong());
        }
        return true;
    }

    // WHY: each application words its own 429 and logs its own event.
    protected abstract TooManyRequestsException refusal(long retryAfterSeconds);
}
