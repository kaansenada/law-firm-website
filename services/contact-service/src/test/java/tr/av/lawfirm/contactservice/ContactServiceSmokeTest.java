package tr.av.lawfirm.contactservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import tr.av.lawfirm.websupport.ApiExceptionHandler;

@SpringBootTest
@AutoConfigureMockMvc
@Tag("mongo")
@Testcontainers
class ContactServiceSmokeTest {

    @Container
    static final MongoDBContainer MONGO = MongoTestSupport.newContainer();

    @DynamicPropertySource
    static void mongo(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl(MongoTestSupport.DATABASE));
    }

    @BeforeAll
    static void initializeDatabase() throws Exception {
        MongoTestSupport.initialize(MONGO, "2026-12", 365);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationContext context;

    @Test
    void healthIsUpWithoutAToken() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void theSharedErrorHandlerIsRegistered() {
        assertThat(context.getBeansOfType(ApiExceptionHandler.class)).hasSize(1);
    }

    @Test
    void theMailExecutorDoesNotReplaceSpringBootsOwnExecutorAndScheduler() {
        assertThat(context.getBean("applicationTaskExecutor")).isNotNull();
        assertThat(context.getBean(TaskScheduler.class)).isNotNull();
    }

    @Test
    void onlyTheHealthEndpointIsExposed() throws Exception {
        for (String path : new String[] {"/actuator", "/actuator/env", "/actuator/configprops"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, TestCallers.STAFF_BFF))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void itRefusesToStartWithoutItsTokens() {
        assertThatThrownBy(() -> new SpringApplication(ContactServiceApplication.class).run(
                "--spring.mongodb.uri=" + MONGO.getReplicaSetUrl(MongoTestSupport.DATABASE),
                "--server.port=0",
                "--callers.public-token=",
                "--callers.staff-token="))
                .hasStackTraceContaining("CONTACT_SERVICE_PUBLIC_TOKEN needs");
    }
}
