package tr.av.lawfirm.publicbff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import tr.av.lawfirm.websupport.ApiExceptionHandler;

// WHY: no contact service runs here, so this also shows that the site's pages do not need it.
@SpringBootTest(properties = {"OFFICE_NAME=Örnek Hukuk Bürosu", "OFFICE_ADDRESS=Örnek Mah. No:1, İstanbul"})
@AutoConfigureMockMvc
class BffApplicationSmokeTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationContext context;

    @Test
    void contextStartsAndHealthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void officeEndpointServesTheConfiguredOffice() throws Exception {
        mvc.perform(get("/api/v1/office"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Örnek Hukuk Bürosu"))
                .andExpect(jsonPath("$.phone").isEmpty());
    }

    @Test
    void reviewsAreUnavailableByDefaultBecauseTheFlagIsOff() throws Exception {
        mvc.perform(get("/api/v1/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.reviews").isEmpty());
    }

    @Test
    void theSharedErrorHandlerIsRegistered() {
        assertThat(context.getBeansOfType(ApiExceptionHandler.class)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"com.mongodb.client.MongoClient", "org.springframework.data.mongodb.core.MongoTemplate",
            "org.eclipse.angus.mail.smtp.SMTPTransport", "jakarta.mail.Session"})
    void theBffHasNoDatabaseOrMailLibrary(String type) {
        assertThatThrownBy(() -> Class.forName(type)).isInstanceOf(ClassNotFoundException.class);
    }

    @Test
    void onlyTheHealthEndpointIsExposed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/configprops")).andExpect(status().isNotFound());
    }
}
