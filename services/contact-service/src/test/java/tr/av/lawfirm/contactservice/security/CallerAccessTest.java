package tr.av.lawfirm.contactservice.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tr.av.lawfirm.contactservice.TestCallers;
import tr.av.lawfirm.contactservice.contact.ContactRequestController;
import tr.av.lawfirm.contactservice.contact.ContactRequestService;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;

@WebMvcTest(controllers = {ContactRequestController.class, CallerAccessTest.ForgottenController.class})
@Import(CallerAccessTest.ForgottenController.class)
@ExtendWith(OutputCaptureExtension.class)
class CallerAccessTest {

    private static final String BODY = """
            {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","message":"Kira sözleşmesi hakkında",
             "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12"}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean ContactRequestService service;

    @ParameterizedTest
    @CsvSource({
            "GET, /contact-requests?status=NEW",
            "GET, /contact-requests",
            "GET, /contact-requests/6766a1b2c3d4e5f601234567",
            "PUT, /contact-requests/6766a1b2c3d4e5f601234567/status"})
    void thePublicTokenIs403OnEveryReadAndStatusCall(String method, String uri) throws Exception {
        assertThat(send(method, uri, TestCallers.PUBLIC_BFF).getStatus()).isEqualTo(403);
        verifyNoInteractions(service);
    }

    @Test
    void theStaffTokenCannotSubmitAMessage() throws Exception {
        assertThat(send("POST", "/contact-requests", TestCallers.STAFF_BFF).getStatus()).isEqualTo(403);
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /contact-requests",
            "GET, /contact-requests?status=NEW",
            "GET, /contact-requests/6766a1b2c3d4e5f601234567",
            "PUT, /contact-requests/6766a1b2c3d4e5f601234567/status",
            "OPTIONS, /contact-requests",
            "DELETE, /contact-requests/6766a1b2c3d4e5f601234567",
            "GET, /",
            "GET, /nothing-here",
            "GET, /error",
            "GET, /actuator",
            "GET, /actuator/env",
            "GET, /actuator/health/",
            "GET, /actuator/health/liveness",
            "GET, /actuator/health/../../contact-requests?status=NEW",
            "GET, /actuator/health;x=1",
            "GET, /forgotten"})
    void everyPathButHealthIs401WithoutAToken(String method, String uri) throws Exception {
        MockHttpServletResponse response = send(method, uri, null);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Bearer",
            "Bearer ",
            "Bearer wrong-token-wrong-token-wrong-token-wrong",
            "Bearer test-only-public-token-0123456789abcde",
            "Bearer test-only-public-token-0123456789abcdefg",
            "Basic test-only-public-token-0123456789abcdef",
            "test-only-public-token-0123456789abcdef"})
    void anUnknownTokenIs401AndIsNotLogged(String authorization, CapturedOutput output) throws Exception {
        assertThat(send("POST", "/contact-requests", authorization).getStatus()).isEqualTo(401);
        verifyNoInteractions(service);
        assertThat(output.getAll()).doesNotContain("test-only", "wrong-token");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/forgotten", "/error"})
    void aHandlerThatNamesNoCallerRefusesEveryone(String uri) throws Exception {
        assertThat(send("GET", uri, TestCallers.PUBLIC_BFF).getStatus()).isEqualTo(403);
        assertThat(send("GET", uri, TestCallers.STAFF_BFF).getStatus()).isEqualTo(403);
    }

    @ParameterizedTest
    @CsvSource({"test-only-nobody, 401", "staff, 413"})
    void anOversizedBodyIsRefusedForItsSizeOnlyAfterTheTokenIsKnown(String caller, int status) throws Exception {
        String authorization = "staff".equals(caller) ? TestCallers.STAFF_BFF : "Bearer " + caller;

        MockHttpServletResponse response = mvc.perform(request(HttpMethod.POST, URI.create("/contact-requests"))
                .header(HttpHeaders.AUTHORIZATION, authorization).contentType(MediaType.APPLICATION_JSON)
                .content(" ".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES + 1))).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(status);
        verifyNoInteractions(service);
    }

    @Test
    void anUnknownPathWithAKnownTokenServesNothing() throws Exception {
        assertThat(send("GET", "/nothing-here", TestCallers.STAFF_BFF).getStatus()).isEqualTo(404);
    }

    private MockHttpServletResponse send(String method, String uri, String authorization) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), URI.create(uri))
                .contentType(MediaType.APPLICATION_JSON)
                .content(method.equals("PUT") ? "{\"status\":\"ANSWERED\"}" : BODY);
        if (authorization != null) {
            builder.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mvc.perform(builder).andReturn().getResponse();
    }

    @RestController
    static class ForgottenController {

        @GetMapping("/forgotten")
        String forgotten() {
            return "secret";
        }
    }
}
