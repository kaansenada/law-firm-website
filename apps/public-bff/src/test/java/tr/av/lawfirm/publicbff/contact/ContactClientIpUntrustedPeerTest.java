package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static tr.av.lawfirm.publicbff.contact.ClientIpTestSupport.post;
import static tr.av.lawfirm.publicbff.contact.ClientIpTestSupport.remoteAddr;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;

// WHY: each configuration gets its own context, and so its own limiter.
@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
class ContactClientIpUntrustedPeerTest {

    static void assertHeaderIgnored(int port) throws Exception {
        assertThat(remoteAddr(port, "198.51.100.40")).isEqualTo("127.0.0.1");
        for (int i = 1; i <= 5; i++) {
            assertThat(post(port, "198.51.100." + i)).as("request %d", i).isEqualTo(202);
        }
        assertThat(post(port, "198.51.100.200")).isEqualTo(429);
        assertThat(post(port, null)).isEqualTo(429);
    }

    @Nested
    @SpringBootTest(classes = ClientIpTestSupport.App.class, webEnvironment = WebEnvironment.RANDOM_PORT,
            properties = {"CONTACT_RATE_LIMIT=5/10m", "TRUSTED_PROXIES=10.9.9.9/32"})
    class PeerNotInTheList {

        @LocalServerPort
        int port;

        @Test
        void forwardedForFromAnUntrustedPeerIsIgnored() throws Exception {
            assertHeaderIgnored(port);
        }
    }

    @Nested
    @SpringBootTest(classes = ClientIpTestSupport.App.class, webEnvironment = WebEnvironment.RANDOM_PORT,
            properties = {"CONTACT_RATE_LIMIT=5/10m", "TRUSTED_PROXIES="})
    class EmptyListTrustsNoProxy {

        @LocalServerPort
        int port;

        @Test
        void forwardedForIsIgnored() throws Exception {
            assertHeaderIgnored(port);
        }
    }
}
