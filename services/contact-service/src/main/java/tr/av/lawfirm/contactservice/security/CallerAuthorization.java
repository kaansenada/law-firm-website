package tr.av.lawfirm.contactservice.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// WHY: closed by default: a handler that names no allowed caller is refused to everyone.
@Configuration(proxyBeanMethods = false)
public class CallerAuthorization implements WebMvcConfigurer, HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(CallerAuthorization.class);

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns(CallerAuthenticationFilter.HEALTH_PATH);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // WHY: the error page is rendered for a request that was already checked.
        if (request.getDispatcherType() == DispatcherType.ERROR) {
            return true;
        }
        Object caller = request.getAttribute(CallerAuthenticationFilter.CALLER_ATTRIBUTE);
        AllowedCaller allowed = handler instanceof HandlerMethod method
                ? method.getMethodAnnotation(AllowedCaller.class) : null;
        if (allowed == null || Arrays.stream(allowed.value()).noneMatch(name -> name == caller)) {
            log.warn("caller.forbidden caller={}", caller);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return true;
    }
}
