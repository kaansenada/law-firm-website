package tr.av.lawfirm.contactservice.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import tr.av.lawfirm.contactservice.MongoTestSupport;
import tr.av.lawfirm.contactservice.TestCallers;
import tr.av.lawfirm.websupport.ContractValidator;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;

@SpringBootTest
@AutoConfigureMockMvc
@Tag("mongo")
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class ContactServiceContractTest {

    private static final ContractValidator CONTRACT = new ContractValidator("contact-service.yaml");
    private static final String PATH = "/contact-requests";
    private static final String VALID = """
            {"fullName":"Ayşe Yılmaz","email":"ayse.test@example.com","phone":null,
             "message":"Kira sözleşmesi hakkında görüşmek istiyorum.",
             "privacyNoticeRead":true,"privacyNoticeVersion":"2026-12"}
            """;
    private static final Instant BASE = Instant.parse("2026-12-21T10:00:00Z");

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

    @Autowired MockMvc mvc;
    @Autowired MongoTemplate mongo;

    @BeforeEach
    void clean() {
        mongo.remove(new Query(), ContactRequestDocument.COLLECTION);
    }

    @Test
    void aStoredRequestIs201WithItsId(CapturedOutput output) throws Exception {
        MockHttpServletResponse response = create(VALID);

        assertThat(response.getStatus()).isEqualTo(201);
        String id = JsonPath.read(response.getContentAsString(), "$.id");
        assertThat(mongo.findById(id, ContactRequestDocument.class)).isNotNull();
        CONTRACT.assertMatches(SimpleRequest.Builder.post(PATH)
                .withHeader(HttpHeaders.AUTHORIZATION, TestCallers.PUBLIC_BFF)
                .withContentType(MediaType.APPLICATION_JSON_VALUE)
                .withBody(VALID)
                .build(), response);
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    @Test
    void paddedValuesAreStoredStrippedAndABlankPhoneAsNone() throws Exception {
        String padded = VALID.replace("\"Ayşe Yılmaz\"", "\"  Ayşe Yılmaz  \"").replace("\"phone\":null", "\"phone\":\"       \"");

        assertThat(create(padded).getStatus()).isEqualTo(201);

        assertThat(mongo.findAll(Document.class, ContactRequestDocument.COLLECTION)).singleElement()
                .satisfies(doc -> assertThat(doc.getString("fullName")).isEqualTo("Ayşe Yılmaz"))
                .satisfies(doc -> assertThat(doc).doesNotContainKey("phone"));
    }

    // WHY: the BFF validates too; these rules protect the stored data from any other caller.
    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"fullName\":\"   A   \",\"email\":\"ayse.test@example.com\",\"message\":\"         x\",\"privacyNoticeRead\":true,\"privacyNoticeVersion\":\"2026-12\"}",
            "{\"fullName\":\"Ayşe Yılmaz\",\"email\":\"ayse.test-at-example.com\",\"phone\":\"abc\",\"message\":\"Kira sözleşmesi hakkında\",\"privacyNoticeRead\":false,\"privacyNoticeVersion\":\"12-2026\"}",
            "{\"fullName\":\"Ayşe Yılmaz\",\"email\":\"ayse.test@example.com\",\"message\":\"Kira sözleşmesi hakkında\",\"privacyNoticeRead\":true,\"privacyNoticeVersion\":\"2026-12\",\"website\":\"\"}",
            "{\"fullName\": ayse.test@example.com"})
    void anInvalidBodyIs400AndNothingIsStored(String body, CapturedOutput output) throws Exception {
        MockHttpServletResponse response = create(body);

        assertThat(response.getStatus()).isEqualTo(400);
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, response);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"privacyNoticeRead\":true | \"privacyNoticeRead\":\"true\"",
            "\"privacyNoticeRead\":true | \"privacyNoticeRead\":1",
            "\"fullName\":\"Ayşe Yılmaz\" | \"fullName\":true",
            "\"phone\":null | \"phone\":5551234567"})
    void aValueOfTheWrongJsonTypeIs400AndNothingIsStored(String right, String wrong) throws Exception {
        String body = VALID.replace(right, wrong);
        assertThat(body).isNotEqualTo(VALID);

        MockHttpServletResponse response = create(body);

        assertThat(response.getStatus()).isEqualTo(400);
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, response);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "fullName | Ayşe\\nYılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\tYılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u2028Yılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u2029Yılmaz | INVALID_FORMAT",
            "fullName | Ayşe\\u0085Yılmaz | INVALID_FORMAT",
            "email | a@b | INVALID_FORMAT",
            "email | '' | REQUIRED"})
    void aRefusedValueIs400WithOneErrorAndNothingIsStored(String field, String value, String code) throws Exception {
        MockHttpServletResponse response = create(with(field, value));

        assertThat(response.getStatus()).isEqualTo(400);
        String problem = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<List<String>>read(problem, "$.errors[*].field")).containsExactly(field);
        assertThat(JsonPath.<List<String>>read(problem, "$.errors[*].code")).containsExactly(code);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "fullName | Şükrü Çağrı Öztürk", "fullName | क्\\u200Dष नाम", "email | a@b.co"})
    void anOrdinaryValueIsStored(String field, String value) throws Exception {
        assertThat(create(with(field, value)).getStatus()).isEqualTo(201);
    }

    // WHY: the value goes into the JSON as written, so an escape stays an escape.
    private static String with(String field, String value) {
        String body = VALID.replaceFirst("\"" + field + "\":\"[^\"]*\"",
                Matcher.quoteReplacement("\"" + field + "\":\"" + value + "\""));
        assertThat(body).isNotEqualTo(VALID);
        return body;
    }

    @Test
    void aWrongContentTypeIs415AndNothingIsStoredOrChanged() throws Exception {
        String id = insert("Durum", BASE, "NEW");

        MockHttpServletResponse created = sendAsText(HttpMethod.POST, PATH, TestCallers.PUBLIC_BFF, VALID);
        MockHttpServletResponse changed = sendAsText(HttpMethod.PUT, PATH + "/" + id + "/status",
                TestCallers.STAFF_BFF, "{\"status\":\"ANSWERED\"}");

        assertThat(created.getStatus()).isEqualTo(415);
        assertThat(changed.getStatus()).isEqualTo(415);
        assertThat(created.getContentAsString(StandardCharsets.UTF_8)).contains("Desteklenmeyen içerik türü");
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, created);
        CONTRACT.assertResponseMatches(PATH + "/" + id + "/status", Request.Method.PUT, changed);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isEqualTo(1);
        assertThat(stored(id).getString("status")).isEqualTo("NEW");
    }

    @Test
    void aBodyOverTheLimitIs413AndNothingIsStoredOrChanged(CapturedOutput output) throws Exception {
        String id = insert("Durum", BASE, "NEW");
        String padding = " ".repeat(RequestSizeLimitFilter.MAX_BODY_BYTES);

        MockHttpServletResponse created = create(VALID + padding);
        MockHttpServletResponse changed = setStatus(id, "{\"status\":\"ANSWERED\"}" + padding);

        assertThat(created.getStatus()).isEqualTo(413);
        assertThat(changed.getStatus()).isEqualTo(413);
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, created);
        CONTRACT.assertResponseMatches(PATH + "/" + id + "/status", Request.Method.PUT, changed);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isEqualTo(1);
        assertThat(stored(id).getString("status")).isEqualTo("NEW");
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    @Test
    void anOutdatedNoticeVersionIs409AndNothingIsStored() throws Exception {
        MockHttpServletResponse response = create(VALID.replace("2026-12", "2026-06"));

        assertThat(response.getStatus()).isEqualTo(409);
        CONTRACT.assertResponseMatches(PATH, Request.Method.POST, response);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).isZero();
    }

    @Test
    void theListIsNewestFirstInPagesOfTwentyWithTheTotalOfThatStatus() throws Exception {
        for (int i = 1; i <= 23; i++) {
            insert("Kisi " + i, BASE.plusSeconds(i), "NEW");
        }
        insert("Yanitlanan", BASE.plusSeconds(99), "ANSWERED");

        MockHttpServletResponse first = staffGet("?status=NEW");
        MockHttpServletResponse second = staffGet("?status=NEW&page=2");
        MockHttpServletResponse past = staffGet("?status=NEW&page=3");

        List<String> firstNames = JsonPath.read(first.getContentAsString(), "$.items[*].fullName");
        List<String> secondNames = JsonPath.read(second.getContentAsString(), "$.items[*].fullName");
        assertThat(firstNames).hasSize(20).startsWith("Kisi 23", "Kisi 22").endsWith("Kisi 4");
        assertThat(secondNames).containsExactly("Kisi 3", "Kisi 2", "Kisi 1");
        assertThat(JsonPath.<Integer>read(first.getContentAsString(), "$.total")).isEqualTo(23);
        assertThat(JsonPath.<List<String>>read(past.getContentAsString(), "$.items")).isEmpty();
        assertThat(JsonPath.<Integer>read(past.getContentAsString(), "$.total")).isEqualTo(23);
        assertThat(JsonPath.<List<String>>read(staffGet("?status=ANSWERED").getContentAsString(), "$.items[*].fullName"))
                .containsExactly("Yanitlanan");
        for (MockHttpServletResponse response : List.of(first, second, past)) {
            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
            CONTRACT.assertResponseMatches(PATH, Request.Method.GET, response);
        }
    }

    @Test
    void requestsOfTheSameMomentAreOrderedByIdSoNoneRepeatsOrGoesMissingBetweenPages() throws Exception {
        for (int i = 0; i < 25; i++) {
            insert("Ayni An", BASE, "NEW");
        }

        List<String> ids = new java.util.ArrayList<>();
        ids.addAll(JsonPath.read(staffGet("?status=NEW").getContentAsString(), "$.items[*].id"));
        ids.addAll(JsonPath.read(staffGet("?status=NEW&page=2").getContentAsString(), "$.items[*].id"));

        assertThat(ids).hasSize(25).doesNotHaveDuplicates().isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?status=", "?status=new", "?status=DONE", "?status=NEW&page=0",
            "?status=NEW&page=-1", "?status=NEW&page=abc", "?status=NEW&page=100001"})
    void aBadStatusOrPageIs400(String query) throws Exception {
        MockHttpServletResponse response = staffGet(query);

        assertThat(response.getStatus()).isEqualTo(400);
        CONTRACT.assertResponseMatches(PATH, Request.Method.GET, response);
    }

    @Test
    void oneRequestCarriesTheNoticeVersionAndWhetherTheEmailIsPending(CapturedOutput output) throws Exception {
        String id = insert("Ayşe Yılmaz", BASE, "NEW");
        mongo.getCollection(ContactRequestDocument.COLLECTION).updateOne(new Document("_id", new ObjectId(id)),
                new Document("$set", new Document("notificationDueAt", Date.from(BASE))));

        MockHttpServletResponse response = staffGet("/" + id);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"fullName\":\"Ayşe Yılmaz\"", "\"phone\":null", "\"privacyNoticeVersion\":\"2026-12\"",
                        "\"notificationPending\":true", "\"createdAt\":\"2026-12-21T10:00:00Z\"")
                .doesNotContain("acknowledgedAt", "notificationDueAt");
        CONTRACT.assertResponseMatches(PATH + "/" + id, Request.Method.GET, response);
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"6766a1b2c3d4e5f601234567", "not-an-object-id"})
    void anUnknownOrDeletedRequestIs404(String id) throws Exception {
        MockHttpServletResponse read = staffGet("/" + id);
        MockHttpServletResponse change = setStatus(id, "{\"status\":\"ANSWERED\"}");

        assertThat(read.getStatus()).isEqualTo(404);
        assertThat(change.getStatus()).isEqualTo(404);
        CONTRACT.assertResponseMatches(PATH + "/" + id, Request.Method.GET, read);
        CONTRACT.assertResponseMatches(PATH + "/" + id + "/status", Request.Method.PUT, change);
        assertThat(mongo.count(new Query(), ContactRequestDocument.COLLECTION)).as("never created").isZero();
    }

    @ParameterizedTest
    @CsvSource({"NEW,ANSWERED", "ANSWERED,NEW", "NEW,NEW", "ANSWERED,ANSWERED"})
    void aStatusChangeIs204AlsoWhenTheRequestAlreadyHasThatStatus(String from, String to) throws Exception {
        String id = insert("Durum", BASE, from);

        MockHttpServletResponse response = setStatus(id, "{\"status\":\"" + to + "\"}");

        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(response.getContentAsString()).isEmpty();
        CONTRACT.assertResponseMatches(PATH + "/" + id + "/status", Request.Method.PUT, response);
        assertThat(stored(id).getString("status")).isEqualTo(to);
    }

    @Test
    void aStatusChangeWhileTheEmailIsPendingWritesOnlyTheStatus() throws Exception {
        String id = insert("Bekleyen", BASE, "NEW");
        mongo.getCollection(ContactRequestDocument.COLLECTION).updateOne(new Document("_id", new ObjectId(id)),
                new Document("$set", new Document("notificationDueAt", Date.from(BASE.plusSeconds(120)))));
        Document expected = stored(id);
        expected.put("status", "ANSWERED");

        assertThat(setStatus(id, "{\"status\":\"ANSWERED\"}").getStatus()).isEqualTo(204);

        assertThat(stored(id)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}", "{\"status\":\"DONE\"}", "{\"status\":1}",
            "{\"status\":\"NEW\",\"fullName\":\"x\"}", "not json"})
    void anInvalidStatusChangeIs400AndChangesNothing(String body) throws Exception {
        String id = insert("Durum", BASE, "NEW");

        MockHttpServletResponse response = setStatus(id, body);

        assertThat(response.getStatus()).isEqualTo(400);
        CONTRACT.assertResponseMatches(PATH + "/" + id + "/status", Request.Method.PUT, response);
        assertThat(stored(id).getString("status")).isEqualTo("NEW");
    }

    @Test
    void refusalsFollowTheContract() throws Exception {
        MockHttpServletResponse unknown = send(HttpMethod.GET, PATH + "?status=NEW", null, null);
        MockHttpServletResponse wrong = send(HttpMethod.GET, PATH + "?status=NEW", TestCallers.PUBLIC_BFF, null);

        assertThat(unknown.getStatus()).isEqualTo(401);
        assertThat(wrong.getStatus()).isEqualTo(403);
        CONTRACT.assertResponseMatches(PATH, Request.Method.GET, unknown);
        CONTRACT.assertResponseMatches(PATH, Request.Method.GET, wrong);
    }

    @Test
    void anUnreadableStoredRequestIsAGeneric500WithoutItsContent(CapturedOutput output) throws Exception {
        String id = insert("Ayşe Yılmaz", BASE, "answered");

        MockHttpServletResponse response = staffGet("/" + id);

        assertThat(response.getStatus()).isEqualTo(500);
        CONTRACT.assertResponseMatches(PATH + "/" + id, Request.Method.GET, response);
        assertThat(response.getContentAsString()).doesNotContain("Ayşe", "answered");
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    private MockHttpServletResponse create(String body) throws Exception {
        return send(HttpMethod.POST, PATH, TestCallers.PUBLIC_BFF, body);
    }

    private MockHttpServletResponse staffGet(String suffix) throws Exception {
        return send(HttpMethod.GET, PATH + suffix, TestCallers.STAFF_BFF, null);
    }

    private MockHttpServletResponse setStatus(String id, String body) throws Exception {
        return send(HttpMethod.PUT, PATH + "/" + id + "/status", TestCallers.STAFF_BFF, body);
    }

    private MockHttpServletResponse send(HttpMethod method, String uri, String authorization, String body)
            throws Exception {
        MockHttpServletRequestBuilder builder = request(method, java.net.URI.create(uri));
        if (authorization != null) {
            builder.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body.getBytes(StandardCharsets.UTF_8));
        }
        return mvc.perform(builder).andReturn().getResponse();
    }

    private MockHttpServletResponse sendAsText(HttpMethod method, String uri, String authorization, String body)
            throws Exception {
        return mvc.perform(request(method, java.net.URI.create(uri)).header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.TEXT_PLAIN).content(body)).andReturn().getResponse();
    }

    private String insert(String fullName, Instant createdAt, String status) {
        ObjectId id = new ObjectId();
        mongo.insert(new Document("_id", id).append("fullName", fullName).append("email", "test@example.com")
                .append("message", "Deneme mesajı").append("privacyNoticeVersion", "2026-12")
                .append("acknowledgedAt", Date.from(createdAt)).append("createdAt", Date.from(createdAt))
                .append("status", status), ContactRequestDocument.COLLECTION);
        return id.toHexString();
    }

    private Document stored(String id) {
        return mongo.findOne(Query.query(Criteria.where("_id").is(new ObjectId(id))), Document.class,
                ContactRequestDocument.COLLECTION);
    }
}
