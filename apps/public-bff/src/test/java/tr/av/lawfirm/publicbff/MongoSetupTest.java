package tr.av.lawfirm.publicbff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

@Tag("mongo")
@Testcontainers
class MongoSetupTest {

    @Container
    static final MongoDBContainer MONGO = MongoTestSupport.newContainer();

    private static MongoClient client;

    @BeforeAll
    static void connect() {
        client = MongoClients.create(MONGO.getReplicaSetUrl());
    }

    @AfterAll
    static void disconnect() {
        client.close();
    }

    @BeforeEach
    void emptyDatabase() {
        client.getDatabase(MongoTestSupport.DATABASE).drop();
    }

    @Test
    void aNewVersionBecomesTheOnlyActiveNoticeAndExistingRecordsKeepTheirProof() throws Exception {
        MongoTestSupport.initialize(MONGO, "2026-12", 365);
        assertThat(notice("2026-12").getDate("publishedAt")).isEqualTo(Date.from(Instant.parse("2026-12-01T00:00:00Z")));
        notices().updateOne(Filters.eq("_id", "2026-12"), Updates.set("contentSha256", "approved-text-hash"));
        Document original = notice("2026-12");

        MongoTestSupport.initialize(MONGO, "2026-12", 365);
        assertThat(notice("2026-12")).isEqualTo(original);

        MongoTestSupport.initialize(MONGO, "2027-01", 365);
        assertThat(notices().find(Filters.eq("active", true))).singleElement()
                .satisfies(active -> assertThat(active.getString("_id")).isEqualTo("2027-01"));
        assertThat(notice("2027-01").getDate("publishedAt")).isCloseTo(new Date(), Duration.ofMinutes(1).toMillis());

        MongoTestSupport.initialize(MONGO, "2026-12", 365);
        assertThat(notice("2026-12")).isEqualTo(original);
        assertThat(notice("2027-01").getBoolean("active")).isFalse();
    }

    @Test
    void theInitScriptFailsClearlyWithoutItsConfiguration() throws Exception {
        ExecResult result = MongoTestSupport.runInitScript(MONGO, "PRIVACY_NOTICE_CURRENT_VERSION=",
                "CONTACT_RETENTION_DAYS=365");

        assertThat(result.getExitCode()).isNotZero();
        assertThat(result.getStdout() + result.getStderr()).contains("PRIVACY_NOTICE_CURRENT_VERSION is missing");
    }

    @Test
    void aTtlMismatchStopsStartupBeforeTheWebServerAcceptsTraffic() throws Exception {
        MongoTestSupport.initialize(MONGO, "2026-12", 30);

        assertStartupFailsWith("ttl_createdAt");
    }

    @Test
    void anInactiveNoticeStopsStartupAndTheMessageNamesTheCommandToRun() throws Exception {
        MongoTestSupport.initialize(MONGO, "2026-06", 365);

        assertStartupFailsWith("exec mongo mongosh --quiet docker-entrypoint-initdb.d/init.js");
        assertThat(notice("2026-12")).as("the BFF never creates a legal record").isNull();
    }

    private static void assertStartupFailsWith(String message) {
        AtomicBoolean webServerStarted = new AtomicBoolean();
        SpringApplication app = new SpringApplication(BffApplication.class);
        app.addListeners((ApplicationListener<WebServerInitializedEvent>) event -> webServerStarted.set(true));

        assertThatThrownBy(() -> app.run(
                "--spring.mongodb.uri=" + MONGO.getReplicaSetUrl(MongoTestSupport.DATABASE),
                "--server.port=0",
                "--bff.contact.retention-days=365",
                "--bff.privacy.current-notice-version=2026-12",
                "--bff.office.name=Örnek Hukuk Bürosu",
                "--bff.office.address=Örnek Mah. No:1, İstanbul"))
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .rootCause().hasMessageContaining(message);
        assertThat(webServerStarted).isFalse();
    }

    private static MongoCollection<Document> notices() {
        return client.getDatabase(MongoTestSupport.DATABASE).getCollection("privacy_notices");
    }

    private static Document notice(String version) {
        return notices().find(Filters.eq("_id", version)).first();
    }
}
