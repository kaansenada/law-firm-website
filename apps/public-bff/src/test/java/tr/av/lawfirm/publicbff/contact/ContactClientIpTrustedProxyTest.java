package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static tr.av.lawfirm.publicbff.contact.ClientIpTestSupport.post;
import static tr.av.lawfirm.publicbff.contact.ClientIpTestSupport.remoteAddr;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

// WHY: each test uses its own client IPs, because the cached context shares one limiter.
@SpringBootTest(classes = ClientIpTestSupport.App.class, webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "CONTACT_RATE_LIMIT=5/10m")
class ContactClientIpTrustedProxyTest {

    @LocalServerPort
    int port;

    @Test
    void varyingFakeLeftmostEntriesDoNotBypassTheLimit() throws Exception {
        String realClient = "198.51.100.10";
        for (int i = 1; i <= 5; i++) {
            assertThat(post(port, "203.0.113." + i + ", " + realClient)).as("request %d", i).isEqualTo(202);
        }
        assertThat(post(port, "203.0.113.99, " + realClient)).isEqualTo(429);
        assertThat(post(port, "127.0.0.1, 10.0.0.1, 203.0.113.100, " + realClient)).isEqualTo(429);
    }

    @Test
    void differentClientsAppendedByTheProxyGetSeparateBuckets() throws Exception {
        String clientA = "198.51.100.20";
        String clientB = "198.51.100.21";
        for (int i = 1; i <= 5; i++) {
            assertThat(post(port, clientA)).isEqualTo(202);
        }
        assertThat(post(port, clientA)).isEqualTo(429);
        assertThat(post(port, clientA + ", " + clientB)).isEqualTo(202);
    }

    @Test
    void clientIpIsTheRightmostUntrustedEntry() throws Exception {
        assertThat(remoteAddr(port, "203.0.113.7, 198.51.100.30")).isEqualTo("198.51.100.30");
        assertThat(remoteAddr(port, "203.0.113.7, 198.51.100.31, 127.0.0.1")).isEqualTo("198.51.100.31");
        assertThat(remoteAddr(port, null)).isEqualTo("127.0.0.1");
    }
}
