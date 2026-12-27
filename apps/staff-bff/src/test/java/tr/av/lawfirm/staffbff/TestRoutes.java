package tr.av.lawfirm.staffbff;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// WHY: login does not exist yet, and the session cookie and the logged-in answers need a logged-in caller.
@TestConfiguration(proxyBeanMethods = false)
@Import(TestRoutes.Routes.class)
class TestRoutes {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain testRouteSecurity(HttpSecurity http) {
        return http.securityMatcher("/test/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    @RestController
    static class Routes {

        @GetMapping("/test/login")
        int login(HttpServletRequest request, HttpServletResponse response) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated("test", null, List.of()));
            new HttpSessionSecurityContextRepository().saveContext(context, request, response);
            return request.getSession().getMaxInactiveInterval();
        }

        // WHY: outside /test, so the answer passes through the real security chain.
        @GetMapping("/api/v1/test-failure")
        void boom() {
            throw new IllegalStateException("test only");
        }
    }
}
