package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "TRUSTED_PROXIES=10.0.0.1/32")
class LoginLimitUntrustedPeerTest {

    @LocalServerPort
    private int port;

    @Test
    void anUntrustedCallerCannotGetANewLimitByNamingAnotherAddress() throws Exception {
        for (int attempt = 1; attempt <= 6; attempt++) {
            Browser browser = new Browser(port).through("203.0.113." + attempt);
            browser.get("/api/v1/session");

            assertThat(browser.logIn("someone", "wrong").statusCode()).isEqualTo(attempt <= 5 ? 401 : 429);
        }
    }
}
