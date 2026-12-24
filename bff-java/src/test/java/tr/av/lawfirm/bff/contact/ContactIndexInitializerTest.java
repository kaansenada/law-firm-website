package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import tr.av.lawfirm.bff.BffApplication;

@Testcontainers(disabledWithoutDocker = true)
class ContactIndexInitializerTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:8.0"));

    @Test
    void ttlMismatchStopsStartupBeforeTheWebServerAcceptsTraffic() {
        String uri = MONGO.getReplicaSetUrl("ttl_mismatch");
        try (MongoClient client = MongoClients.create(uri)) {
            new MongoTemplate(client, "ttl_mismatch").indexOps(ContactRequestDocument.COLLECTION)
                    .createIndex(new Index().on("createdAt", Sort.Direction.ASC)
                            .named(ContactIndexInitializer.TTL_INDEX).expire(Duration.ofDays(30)));
        }

        AtomicBoolean webServerStarted = new AtomicBoolean();
        SpringApplication app = new SpringApplication(BffApplication.class);
        app.addListeners((ApplicationListener<WebServerInitializedEvent>) event -> webServerStarted.set(true));

        assertThatThrownBy(() -> app.run(
                "--spring.mongodb.uri=" + uri,
                "--server.port=0",
                "--bff.contact.retention-days=365",
                "--bff.office.name=Örnek Hukuk Bürosu",
                "--bff.office.address=Örnek Mah. No:1, İstanbul"))
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .rootCause().hasMessageContaining(ContactIndexInitializer.TTL_INDEX);
        assertThat(webServerStarted).isFalse();
    }
}
