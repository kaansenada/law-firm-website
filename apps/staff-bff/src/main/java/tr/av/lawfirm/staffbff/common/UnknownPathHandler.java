package tr.av.lawfirm.staffbff.common;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

// WHY: ahead of the shared handler, whose answer would quote the path in English.
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UnknownPathHandler {

    @ExceptionHandler(NoHandlerFoundException.class)
    public ProblemDetail unknownPath() {
        return StaffProblem.NOT_FOUND.body();
    }
}
