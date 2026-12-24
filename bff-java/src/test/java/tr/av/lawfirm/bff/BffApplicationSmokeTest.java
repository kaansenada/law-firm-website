package tr.av.lawfirm.bff;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = {"OFFICE_NAME=Örnek Hukuk Bürosu", "OFFICE_ADDRESS=Örnek Mah. No:1, İstanbul"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class BffApplicationSmokeTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:8.0"));

    @Autowired
    private MockMvc mvc;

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
    void onlyTheHealthEndpointIsExposed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/configprops")).andExpect(status().isNotFound());
    }
}
