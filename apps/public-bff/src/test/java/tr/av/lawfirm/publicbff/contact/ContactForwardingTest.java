package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.publicbff.OpenApiContract;
import tr.av.lawfirm.websupport.StubContactService;

// WHY: the real client against a stub, so what a visitor gets for each answer of the service is shown end to end.
@WebMvcTest(ContactController.class)
@Import({ContactService.class, ContactServiceClient.class})
@ExtendWith(OutputCaptureExtension.class)
class ContactForwardingTest {

    private static final String PATH = "/api/v1/contact-requests";
    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);
    private static final StubContactService STUB = startStub();

    @DynamicPropertySource
    static void contactService(DynamicPropertyRegistry registry) {
        registry.add("bff.contact-service.url", STUB::url);
    }

    @AfterAll
    static void stop() throws IOException {
        STUB.close();
    }

    @Autowired MockMvc mvc;

    @Test
    void aStoredRequestIs202(CapturedOutput output) throws Exception {
        STUB.answer(201, "Content-Type: application/json\r\n", "{\"id\":\"1\"}");

        MockHttpServletResponse response = send(ContactContractTest.VALID);

        assertThat(response.getStatus()).isEqualTo(202);
        OpenApiContract.assertPostMatches(PATH, ContactContractTest.VALID, response);
        assertThat(STUB.received).hasSize(1);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void theServices409IsTodays409Text() throws Exception {
        STUB.answer(409, "Content-Type: application/problem+json\r\n", "{\"title\":\"Conflict\",\"status\":409}");

        MockHttpServletResponse response = send(ContactContractTest.VALID);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains(NoticeVersionMismatchException.TITLE, NoticeVersionMismatchException.DETAIL)
                .doesNotContain("Conflict");
        OpenApiContract.assertPostMatches(PATH, ContactContractTest.VALID, response);
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 500})
    void anUnexpectedAnswerIsTodaysGeneric500(int status, CapturedOutput output) throws Exception {
        STUB.answer(status, "Content-Type: application/problem+json\r\n", "{\"detail\":\"internal detail\"}");

        MockHttpServletResponse response = send(ContactContractTest.VALID);

        assertGeneric500(response);
        assertThat(output).doesNotContain("internal detail", "test-only");
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void aDroppedConnectionIsTodaysGeneric500(CapturedOutput output) throws Exception {
        STUB.answerRaw("", false);

        assertGeneric500(send(ContactContractTest.VALID));
        assertThat(STUB.received).hasSize(1);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void aBotNeverReachesTheService() throws Exception {
        STUB.answer(201, "", "");

        MockHttpServletResponse response =
                send(ContactContractTest.VALID.replace("\"website\":\"\"", "\"website\":\"http://spam.example\""));

        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(STUB.received).isEmpty();
    }

    private static void assertGeneric500(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("{\"detail\":\"Lütfen daha sonra tekrar deneyin.\",\"status\":500,"
                        + "\"title\":\"Beklenmeyen bir hata oluştu\"}");
        OpenApiContract.assertPostMatches(PATH, ContactContractTest.VALID, response);
    }

    private MockHttpServletResponse send(String body) throws Exception {
        String ip = "203.0.113." + NEXT_IP.getAndIncrement();
        return mvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(StandardCharsets.UTF_8))
                        .with(request -> {
                            request.setRemoteAddr(ip);
                            return request;
                        }))
                .andReturn().getResponse();
    }

    private static StubContactService startStub() {
        try {
            return new StubContactService();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
