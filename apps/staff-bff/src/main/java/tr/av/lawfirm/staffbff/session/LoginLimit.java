package tr.av.lawfirm.staffbff.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tr.av.lawfirm.staffbff.common.StaffProblem;
import tr.av.lawfirm.staffbff.common.properties.StaffLoginProperties;
import tr.av.lawfirm.staffbff.security.SecurityConfig;
import tr.av.lawfirm.websupport.RateLimitInterceptor;
import tr.av.lawfirm.websupport.RateLimiter;
import tr.av.lawfirm.websupport.TooManyRequestsException;

// WHY: an interceptor runs before the body is parsed, so every attempt that reaches the login counts, however it ends.
@Configuration(proxyBeanMethods = false)
public class LoginLimit implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(LoginLimit.class);

    private final RateLimiter limiter;

    public LoginLimit(StaffLoginProperties properties) {
        this.limiter = new RateLimiter(properties.rateLimitSpec());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(limiter) {
            @Override
            protected TooManyRequestsException refusal(long retryAfterSeconds) {
                log.info("session.login_rate_limited retry_after_s={}", retryAfterSeconds);
                return StaffProblem.TOO_MANY_ATTEMPTS.retryAfter(retryAfterSeconds);
            }
        }).addPathPatterns(SecurityConfig.SESSION_PATH);
    }
}
