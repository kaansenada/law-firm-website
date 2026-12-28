package tr.av.lawfirm.websupport;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    static final String VALIDATION_TITLE = "Geçersiz istek";
    static final String VALIDATION_DETAIL = "Lütfen işaretli alanları kontrol edin.";
    static final String UNREADABLE_DETAIL = "İstek gövdesi okunamadı.";
    static final String UNSUPPORTED_TYPE_TITLE = "Desteklenmeyen içerik türü";
    static final String UNSUPPORTED_TYPE_DETAIL = "Bu içerik türü desteklenmiyor. İstek JSON biçiminde gönderilmelidir.";
    static final String INTERNAL_TITLE = "Beklenmeyen bir hata oluştu";
    static final String INTERNAL_DETAIL = "Lütfen daha sonra tekrar deneyin.";

    public record FieldViolation(String field, String code, String message) {
    }

    private record Rule(String code, String message) {
    }

    private static final Map<String, Rule> RULES = Map.ofEntries(
            Map.entry("NotBlank", new Rule("REQUIRED", "Bu alan zorunludur.")),
            Map.entry("NotNull", new Rule("REQUIRED", "Bu alan zorunludur.")),
            Map.entry("NotEmpty", new Rule("REQUIRED", "Bu alan zorunludur.")),
            Map.entry("Size", new Rule("INVALID_LENGTH", "Uzunluk izin verilen aralıkta değil.")),
            Map.entry("Email", new Rule("INVALID_FORMAT", "Geçerli bir e-posta adresi giriniz.")),
            Map.entry("Pattern", new Rule("INVALID_FORMAT", "Biçim geçersiz.")),
            Map.entry("AssertTrue", new Rule("MUST_BE_TRUE", "Devam etmek için bu alanı işaretleyiniz.")),
            Map.entry("typeMismatch", new Rule("INVALID_TYPE", "Değer türü geçersiz.")));

    private static final String FALLBACK_MESSAGE = "Geçersiz değer.";

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<FieldViolation> errors = ex.getBindingResult().getAllErrors().stream()
                .map(ApiExceptionHandler::toViolation)
                .sorted(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::code))
                .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, VALIDATION_DETAIL);
        problem.setTitle(VALIDATION_TITLE);
        problem.setProperty("errors", errors);

        // WHY: log field names only; rejected values may be personal data.
        log.info("request.validation_failed fields={}", errors.stream().map(FieldViolation::field).distinct().toList());
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // WHY: the parser's message can quote the payload, so a fixed text replaces it.
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, UNREADABLE_DETAIL);
        problem.setTitle(VALIDATION_TITLE);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, UNSUPPORTED_TYPE_DETAIL);
        problem.setTitle(UNSUPPORTED_TYPE_TITLE);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        // WHY: exception messages and stack traces may hold personal data, so only the types and throwing frame are logged.
        StackTraceElement[] frames = ex.getStackTrace();
        log.error("request.unhandled_exception type={} at={}", ExceptionTypes.chain(ex),
                frames.length > 0 ? frames[0] : "unknown");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_DETAIL);
        problem.setTitle(INTERNAL_TITLE);
        return problem;
    }

    static FieldViolation toViolation(ObjectError error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        String constraint = error.getCode() == null ? "" : error.getCode();
        Rule rule = RULES.get(constraint);
        if (rule != null) {
            return new FieldViolation(field, rule.code(), rule.message());
        }
        return new FieldViolation(field, toUpperSnake(constraint), FALLBACK_MESSAGE);
    }

    // WHY: Locale.ROOT, because under tr_TR "Min" would become "MİN".
    static String toUpperSnake(String constraint) {
        if (constraint.isEmpty()) {
            return "INVALID";
        }
        return constraint.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }
}
