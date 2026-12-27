package tr.av.lawfirm.publicbff.contact;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class NoticeVersionMismatchException extends ErrorResponseException {

    static final String TITLE = "Aydınlatma metni güncellendi";
    static final String DETAIL = "Aydınlatma metni güncellendi. Lütfen sayfayı yenileyip formu tekrar gönderiniz.";

    public NoticeVersionMismatchException() {
        super(HttpStatus.CONFLICT, problem(), null);
    }

    private static ProblemDetail problem() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, DETAIL);
        problem.setTitle(TITLE);
        return problem;
    }
}
