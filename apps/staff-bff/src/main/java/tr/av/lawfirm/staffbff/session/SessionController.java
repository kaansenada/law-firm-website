package tr.av.lawfirm.staffbff.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tr.av.lawfirm.staffbff.common.StaffProblem;
import tr.av.lawfirm.staffbff.security.SecurityConfig;

@RestController
public class SessionController {

    private static final Logger log = LoggerFactory.getLogger(SessionController.class);

    private final CsrfTokenRepository csrfTokens;
    private final StaffAccount account;
    private final StaffSessions sessions;

    SessionController(CsrfTokenRepository csrfTokens, StaffAccount account, StaffSessions sessions) {
        this.csrfTokens = csrfTokens;
        this.account = account;
        this.sessions = sessions;
    }

    // WHY: no consumes on the mapping, or a wrong content type would be refused before the attempt is counted.
    @PostMapping(SecurityConfig.SESSION_PATH)
    public ResponseEntity<Object> logIn(@Valid @RequestBody Credentials credentials, HttpServletRequest request,
            HttpServletResponse response) {
        if (!account.accepts(credentials)) {
            log.info("session.login_failed");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(StaffProblem.LOGIN_FAILED.body());
        }
        sessions.start(request, response);
        log.info("session.login_succeeded");
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping(SecurityConfig.SESSION_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logOut(HttpServletRequest request, HttpServletResponse response) {
        sessions.end(request, response);
        log.info("session.logged_out");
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
