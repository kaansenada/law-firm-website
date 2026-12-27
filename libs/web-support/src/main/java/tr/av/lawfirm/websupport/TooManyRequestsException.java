package tr.av.lawfirm.websupport;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class TooManyRequestsException extends ErrorResponseException {

    public TooManyRequestsException(long retryAfterSeconds, String title, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS, problem(title, detail), null);
        getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
    }

    private static ProblemDetail problem(String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, detail);
        problem.setTitle(title);
        return problem;
    }
}
