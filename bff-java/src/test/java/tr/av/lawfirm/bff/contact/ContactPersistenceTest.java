package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(properties = {
        "bff.contact.notify-to=office@example.com",
        "bff.contact.mail-from=website@example.com",
        // WHY: the tests call the retry themselves, so the schedule must never fire during a run.
        "bff.contact.notification-retry-interval=P1D",
        "bff.office.name=Örnek Hukuk Bürosu",
        "bff.office.address=Örnek Mah. No:1, İstanbul"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith(OutputCaptureExtension.class)
class ContactPersistenceTest {

    static final Path INIT_JS = Path.of("..", "infra", "compose", "mongo-init", "init.js");

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:8.0"))
            .withCopyFileToContainer(MountableFile.forHostPath(INIT_JS), "/init/init.js");

    @DynamicPropertySource
    static void mongo(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl("lawfirm"));
    }

    // WHY: runs before the Spring context starts, as docker-entrypoint-initdb.d would.
    @BeforeAll
    static void runInitScript() throws Exception {
        ExecResult result = MONGO.execInContainer("mongosh", "--quiet", "/init/init.js");
        assertThat(result.getExitCode()).as(result.getStderr()).isZero();
    }

    static final String VALID = """
            {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","phone":"+90 212 555 00 00",
             "message":"Kira sözleşmesi hakkında görüşmek istiyorum.",
             "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12","website":""}
            """;

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;
    @Autowired ContactNotificationRetry retry;
    @Autowired ScheduledTaskHolder scheduledTasks;
    @MockitoBean MailSender mailSender;

    @BeforeEach
    void clean() {
        mongo.remove(new Query(), ContactRequestDocument.COLLECTION);
    }

    @Test
    void initScriptAndBffAgreeOnTheIndexes() {
        List<IndexInfo> indexes = mongo.indexOps(ContactRequestDocument.COLLECTION).getIndexInfo();
        IndexInfo ttl = indexes.stream().filter(i -> i.getName().equals(ContactIndexInitializer.TTL_INDEX)).findFirst().orElseThrow();
        assertThat(ttl.getExpireAfter()).contains(Duration.ofDays(365));
        assertThat(indexes).extracting(IndexInfo::getName).contains(ContactIndexInitializer.INBOX_INDEX);
    }

    @Test
    void storesTheDocumentWithExactlyTheDocumentedFieldsAndMailsTheFirm(CapturedOutput output) throws Exception {
        post(VALID, "198.51.100.1");

        List<Document> stored = mongo.findAll(Document.class, ContactRequestDocument.COLLECTION);
        assertThat(stored).hasSize(1);
        Document doc = stored.getFirst();
        assertThat(doc.keySet()).isEqualTo(Set.of("_id", "fullName", "email", "phone", "message",
                "privacyNoticeVersion", "acknowledgedAt", "createdAt", "status"));
        assertThat(doc.get("_id")).isInstanceOf(org.bson.types.ObjectId.class);
        assertThat(doc.get("createdAt")).as("BSON date, so the TTL index applies").isInstanceOf(java.util.Date.class);
        assertThat(doc.getString("status")).isEqualTo("NEW");
        assertThat(doc.getString("privacyNoticeVersion")).isEqualTo("2026-12");

        verify(mailSender).send(any(SimpleMailMessage.class));
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void mailFailureKeepsTheStoredRequest(CapturedOutput output) throws Exception {
        doThrow(new MailSendException("Mail server connection failed; ayse.test@example.com"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        post(VALID, "198.51.100.2");

        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isEqualTo(1);
        assertThat(output).contains("contact_request.notification_failed");
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void theRetryIsScheduledAtTheConfiguredInterval() {
        assertThat(scheduledTasks.getScheduledTasks()).singleElement()
                .satisfies(scheduled -> assertThat(scheduled.getTask())
                        .isInstanceOfSatisfying(FixedDelayTask.class, task -> {
                            assertThat(task.getIntervalDuration()).isEqualTo(Duration.ofDays(1));
                            assertThat(task.getInitialDelayDuration()).isEqualTo(Duration.ofDays(1));
                        }));
    }

    @Test
    void theNotificationIsAlreadyPendingInMongoWhileTheFirstMailIsBeingSent() throws Exception {
        List<Document> duringSend = new ArrayList<>();
        doAnswer(inv -> duringSend.add(onlyDocument())).when(mailSender).send(any(SimpleMailMessage.class));

        post(VALID, "198.51.100.3");

        assertThat(duringSend).singleElement().satisfies(doc -> assertThat(doc.getDate(DUE_AT).toInstant())
                .isEqualTo(doc.getDate("createdAt").toInstant().plus(ContactRequestDocument.FIRST_ATTEMPT_GRACE)));
        assertThat(onlyDocument()).doesNotContainKey(DUE_AT);
    }

    @Test
    void aFailedNotificationIsRetriedAndOnlyThePendingFieldChanges(CapturedOutput output) throws Exception {
        failMail();
        post(VALID, "198.51.100.4");
        makeDue();
        Document expected = onlyDocument();
        expected.remove(DUE_AT);
        doNothing().when(mailSender).send(any(SimpleMailMessage.class));

        retry.retryPending();
        retry.retryPending();

        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
        assertThat(onlyDocument()).isEqualTo(expected);
        ContactServiceTest.assertNoPersonalData(output);
    }

    @Test
    void aRequestInsideTheGracePeriodIsLeftToItsFirstAttempt() {
        insert("Taze", Instant.now().plus(Duration.ofMinutes(1)));

        retry.retryPending();

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void documentsStoredBeforeTheFieldExistedAreNeverMailed() {
        insert("Eski", null);
        Document before = onlyDocument();
        assertThat(before).doesNotContainKey(DUE_AT);

        retry.retryPending();

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        assertThat(onlyDocument()).isEqualTo(before);
    }

    @Test
    void aStatusChangeDuringTheRetrySurvives() {
        insert("Bekleyen", Instant.now().minusSeconds(60));
        doAnswer(inv -> mongo.updateFirst(new Query(), Update.update("status", "ANSWERED"),
                ContactRequestDocument.COLLECTION)).when(mailSender).send(any(SimpleMailMessage.class));

        retry.retryPending();

        assertThat(onlyDocument()).containsEntry("status", "ANSWERED").doesNotContainKey(DUE_AT);
    }

    @Test
    void aRequestDeletedDuringTheRetryIsNotRecreated() {
        insert("Silinen", Instant.now().minusSeconds(60));
        doAnswer(inv -> mongo.remove(new Query(), ContactRequestDocument.COLLECTION))
                .when(mailSender).send(any(SimpleMailMessage.class));
        retry.retryPending();
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();

        insert("Silinen", Instant.now().minusSeconds(60));
        doAnswer(inv -> {
            mongo.remove(new Query(), ContactRequestDocument.COLLECTION);
            throw new MailSendException("down");
        }).when(mailSender).send(any(SimpleMailMessage.class));
        retry.retryPending();
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();
    }

    @Test
    void aFailedRetryDoesNotRequeueARequestThatAnotherSenderHasDelivered() {
        insert("Gonderilmis", Instant.now().minusSeconds(60));
        doAnswer(inv -> {
            mongo.updateFirst(new Query(), new Update().unset(DUE_AT), ContactRequestDocument.COLLECTION);
            throw new MailSendException("down");
        }).when(mailSender).send(any(SimpleMailMessage.class));

        retry.retryPending();

        assertThat(onlyDocument()).doesNotContainKey(DUE_AT);
    }

    @Test
    void oldestGoesFirstAndARejectedRequestDoesNotBlockTheOthers() {
        Instant now = Instant.now();
        insert("Ikinci", now.minusSeconds(200));
        insert("Birinci", now.minusSeconds(300));
        insert("Ucuncu", now.minusSeconds(100));
        List<String> attempts = new ArrayList<>();
        doAnswer(inv -> {
            String name = inv.<SimpleMailMessage>getArgument(0).getText().lines()
                    .filter(line -> line.startsWith("Ad Soyad: ")).findFirst().orElseThrow().substring(10);
            attempts.add(name);
            if (name.equals("Birinci")) {
                throw new MailSendException("rejected");
            }
            return null;
        }).when(mailSender).send(any(SimpleMailMessage.class));

        retry.retryPending();
        assertThat(attempts).containsExactly("Birinci");

        retry.retryPending();
        assertThat(attempts).containsExactly("Birinci", "Ikinci", "Ucuncu", "Birinci");
        assertThat(onlyPendingNames()).containsExactly("Birinci");
    }

    private static final String DUE_AT = "notificationDueAt";

    private void failMail() {
        doThrow(new MailSendException("Mail server connection failed; ayse.test@example.com"))
                .when(mailSender).send(any(SimpleMailMessage.class));
    }

    private Document onlyDocument() {
        List<Document> stored = mongo.findAll(Document.class, ContactRequestDocument.COLLECTION);
        assertThat(stored).hasSize(1);
        return stored.getFirst();
    }

    private List<String> onlyPendingNames() {
        return mongo.findAll(Document.class, ContactRequestDocument.COLLECTION).stream()
                .filter(doc -> doc.containsKey(DUE_AT)).map(doc -> doc.getString("fullName")).toList();
    }

    private void makeDue() {
        mongo.updateFirst(new Query(), Update.update(DUE_AT, Instant.now().minusSeconds(1)),
                ContactRequestDocument.COLLECTION);
    }

    private void insert(String fullName, Instant dueAt) {
        Date createdAt = Date.from(Instant.now().minus(Duration.ofDays(1)));
        Document doc = new Document("fullName", fullName).append("email", "test@example.com")
                .append("message", "Deneme mesajı").append("privacyNoticeVersion", "2026-12")
                .append("acknowledgedAt", createdAt).append("createdAt", createdAt).append("status", "NEW");
        if (dueAt != null) {
            doc.append(DUE_AT, Date.from(dueAt));
        }
        mongo.insert(doc, ContactRequestDocument.COLLECTION);
    }

    private void post(String body, String ip) throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/contact-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(r -> {
                            r.setRemoteAddr(ip);
                            return r;
                        }))
                .andExpect(status().isAccepted());
    }
}
