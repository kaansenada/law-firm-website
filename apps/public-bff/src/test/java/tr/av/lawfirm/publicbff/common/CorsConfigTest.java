package tr.av.lawfirm.publicbff.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = CorsConfigTest.PingController.class, properties = "bff.cors.allowed-origins=http://localhost:4321,HTTPS://WWW.ISTANBUL-HUKUK.EXAMPLE/")
@Import(CorsConfigTest.PingController.class)
class CorsConfigTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void preflightFromAnAllowedOriginIsAccepted() throws Exception {
        mvc.perform(options("/api/test/ping")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4321")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4321"));
    }

    @Test
    void originsAreNormalizedWithLocaleRoot() throws Exception {
        // WHY: under tr_TR a naive toLowerCase() would produce "ıstanbul" and reject this origin.
        mvc.perform(get("/api/test/ping").header(HttpHeaders.ORIGIN, "https://www.istanbul-hukuk.example"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://www.istanbul-hukuk.example"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Retry-After"));
    }

    @Test
    void preflightFromAnUnknownOriginIsRejected() throws Exception {
        mvc.perform(options("/api/test/ping")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void pathsOutsideApiGetNoCorsHeaders() throws Exception {
        mvc.perform(get("/internal/ping").header(HttpHeaders.ORIGIN, "http://localhost:4321"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @RestController
    static class PingController {

        @GetMapping("/api/test/ping")
        String apiPing() {
            return "pong";
        }

        @GetMapping("/internal/ping")
        String internalPing() {
            return "pong";
        }
    }
}
