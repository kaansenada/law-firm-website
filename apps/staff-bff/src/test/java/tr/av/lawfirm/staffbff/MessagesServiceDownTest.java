package tr.av.lawfirm.staffbff;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tr.av.lawfirm.websupport.ContractValidator;

@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MessagesServiceDownTest {

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        TestAccount.register(registry);
        String closed = closedAddress();
        registry.add("staff.contact-service.url", () -> closed);
    }

    @Test
    void theInboxStartsAndLogsInButTheListIs502(CapturedOutput output) throws Exception {
        Browser browser = new Browser(port);
        browser.get("/api/v1/session");
        assertThat(browser.logIn(TestAccount.USERNAME, TestAccount.PASSWORD).statusCode()).isEqualTo(204);

        HttpResponse<String> response = browser.get("/api/v1/messages?status=NEW");

        assertThat(response.statusCode()).isEqualTo(502);
        new ContractValidator("staff-bff.yaml").assertResponseMatches("/api/v1/messages", Request.Method.GET, response);
        assertThat(output).contains("contact_service.call_failed type=java.net.ConnectException");
    }

    private static String closedAddress() {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
