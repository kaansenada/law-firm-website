package tr.av.lawfirm.publicbff.contact;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class RateLimitExceededException extends ErrorResponseException {

    static final String TITLE = "Çok fazla istek";
    static final String DETAIL = "Kısa sürede çok fazla mesaj gönderildi. Lütfen bir süre sonra tekrar deneyiniz.";

    public RateLimitExceededException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, problem(), null);
        getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
    }

    private static ProblemDetail problem() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, DETAIL);
        problem.setTitle(TITLE);
        return problem;
    }
}
