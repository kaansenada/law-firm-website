package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// WHY: runs under tr_TR, so the MIN code exercises the Turkish-I trap.
@WebMvcTest(controllers = ApiExceptionHandlerTest.ProblemTestController.class)
@Import(ApiExceptionHandlerTest.ProblemTestController.class)
class ApiExceptionHandlerTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    private MockMvc mvc;

    @Test
    void validationErrorsFollowTheValidationProblemSchema() throws Exception {
        String body = """
                {"fullName":"A","email":"not-an-email","phone":"abc",
                 "privacyNoticeRead":false,"count":0}
                """;

        mvc.perform(post("/api/test/problems").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value(ApiExceptionHandler.VALIDATION_TITLE))
                .andExpect(jsonPath("$.detail").value(ApiExceptionHandler.VALIDATION_DETAIL))
                .andExpect(jsonPath("$.errors.length()").value(5))
                .andExpect(jsonPath("$.errors[0].field").value("count"))
                .andExpect(jsonPath("$.errors[0].code").value("MIN"))
                .andExpect(jsonPath("$.errors[1].field").value("email"))
                .andExpect(jsonPath("$.errors[1].code").value("INVALID_FORMAT"))
                .andExpect(jsonPath("$.errors[1].message").value("Geçerli bir e-posta adresi giriniz."))
                .andExpect(jsonPath("$.errors[2].field").value("fullName"))
                .andExpect(jsonPath("$.errors[2].code").value("INVALID_LENGTH"))
                .andExpect(jsonPath("$.errors[3].field").value("phone"))
                .andExpect(jsonPath("$.errors[3].code").value("INVALID_FORMAT"))
                .andExpect(jsonPath("$.errors[4].field").value("privacyNoticeRead"))
                .andExpect(jsonPath("$.errors[4].code").value("MUST_BE_TRUE"))
                .andExpect(jsonPath("$.errors[*].message").isNotEmpty())
                .andExpect(jsonPath("$.errors[0].length()").value(3))
                .andExpect(content().string(not(containsString("not-an-email"))))
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("tr.av"))))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void missingRequiredFieldsAreReportedAsRequired() throws Exception {
        mvc.perform(post("/api/test/problems").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'email')].code").value("REQUIRED"))
                .andExpect(jsonPath("$.errors[?(@.field == 'fullName')].code").value("REQUIRED"))
                .andExpect(jsonPath("$.errors[?(@.field == 'privacyNoticeRead')].code").value("REQUIRED"));
    }

    @Test
    void malformedJsonIsAGeneric400WithoutParserDetails() throws Exception {
        mvc.perform(post("/api/test/problems").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": ayse@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(ApiExceptionHandler.UNREADABLE_DETAIL))
                .andExpect(content().string(not(containsString("ayse@example.com"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void aWrongContentTypeIsATurkish415ThatNamesTheAcceptedType() throws Exception {
        mvc.perform(post("/api/test/problems").contentType(MediaType.TEXT_PLAIN).content("ayse@example.com"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.title").value(ApiExceptionHandler.UNSUPPORTED_TYPE_TITLE))
                .andExpect(jsonPath("$.detail").value(ApiExceptionHandler.UNSUPPORTED_TYPE_DETAIL))
                .andExpect(content().string(not(containsString("text/plain"))))
                .andExpect(content().string(not(containsString("ayse@example.com"))));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/api/test/problems/number?value=ayse@example.com | 400 | Geçersiz istek",
            "/api/test/problems/number | 400 | Geçersiz istek",
            "/api/test/problems/taken | 409 | İstek karşılanamadı"})
    void anErrorRaisedByTheFrameworkIsTurkishAndNotStored(String path, int status, String title) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(content().string(not(containsString("ayse@example.com"))))
                .andExpect(content().string(not(containsString("internal reason"))));
    }

    @Test
    void unexpectedExceptionsBecomeAGeneric500() throws Exception {
        mvc.perform(get("/api/test/problems/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value(ApiExceptionHandler.INTERNAL_DETAIL))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("ayse@example.com"))));
    }

    @Test
    void fallbackCodesUseLocaleRootEvenUnderTurkishLocale() {
        assertThat("Min".toUpperCase()).as("tr_TR trap is active in this JVM").isEqualTo("MİN");
        assertThat(ApiExceptionHandler.toUpperSnake("Min")).isEqualTo("MIN");
        assertThat(ApiExceptionHandler.toUpperSnake("DecimalMin")).isEqualTo("DECIMAL_MIN");
        assertThat(ApiExceptionHandler.toUpperSnake("Digits")).isEqualTo("DIGITS");
    }

    @RestController
    @RequestMapping("/api/test/problems")
    static class ProblemTestController {

        record SampleRequest(
                @NotBlank @Size(min = 2, max = 100) String fullName,
                @NotBlank @Email String email,
                @Pattern(regexp = "^\\+?[0-9 ()\\-]{7,20}$") String phone,
                @NotNull @AssertTrue Boolean privacyNoticeRead,
                @Min(1) Integer count) {
        }

        @PostMapping
        ResponseEntity<Void> create(@Valid @RequestBody SampleRequest request) {
            return ResponseEntity.accepted().build();
        }

        @GetMapping("/number")
        void number(@RequestParam int value) {
        }

        @GetMapping("/taken")
        void taken() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "internal reason");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("internal detail for ayse@example.com");
        }
    }
}
