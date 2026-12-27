package tr.av.lawfirm.websupport;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

public class TooManyRequestsException extends ErrorResponseException {

    public TooManyRequestsException(long retryAfterSeconds, String title, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS, Problems.titled(HttpStatus.TOO_MANY_REQUESTS, title, detail), null);
        getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
    }
}
