package tr.av.lawfirm.staffbff.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tr.av.lawfirm.staffbff.common.StaffProblem;
import tr.av.lawfirm.staffbff.security.SecurityConfig;

@RestController
public class SessionController {

    private final CsrfTokenRepository csrfTokens;

    public SessionController(CsrfTokenRepository csrfTokens) {
        this.csrfTokens = csrfTokens;
    }

    @GetMapping(SecurityConfig.SESSION_PATH)
    public ResponseEntity<Object> current(Principal user, CsrfToken token, HttpServletRequest request,
            HttpServletResponse response) {
        sendCsrfCookie(token, request, response);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(StaffProblem.NOT_LOGGED_IN.body());
        }
        return ResponseEntity.ok(new Session(true));
    }

    // WHY: reading a new token already sets the cookie; one the caller sent is set again, as the contract promises.
    private void sendCsrfCookie(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
        boolean sent = csrfTokens.loadToken(request) != null;
        token.getToken();
        if (sent) {
            csrfTokens.saveToken(token, request, response);
        }
    }
}
