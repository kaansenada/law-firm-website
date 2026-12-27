package tr.av.lawfirm.staffbff.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

@Component
class StaffSessions {

    // WHY: one shared account, so the session needs no name, and the configured one stays out of it.
    private static final String PRINCIPAL = "staff";

    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrfTokens;

    StaffSessions(SecurityContextRepository contexts, CsrfTokenRepository csrfTokens) {
        this.contexts = contexts;
        this.csrfTokens = csrfTokens;
    }

    void start(HttpServletRequest request, HttpServletResponse response) {
        // WHY: a session the caller brought along may be one somebody else knows, so nothing of it is kept.
        discard(request);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        renewCsrfToken(request, response);
    }

    void end(HttpServletRequest request, HttpServletResponse response) {
        discard(request);
        SecurityContextHolder.clearContext();
        renewCsrfToken(request, response);
    }

    private void discard(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private void renewCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
    }
}
