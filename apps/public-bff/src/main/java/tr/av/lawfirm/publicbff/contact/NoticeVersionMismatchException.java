package tr.av.lawfirm.publicbff.contact;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;
import tr.av.lawfirm.websupport.Problems;

public class NoticeVersionMismatchException extends ErrorResponseException {

    static final String TITLE = "Aydınlatma metni güncellendi";
    static final String DETAIL = "Aydınlatma metni güncellendi. Lütfen sayfayı yenileyip formu tekrar gönderiniz.";

    public NoticeVersionMismatchException() {
        super(HttpStatus.CONFLICT, Problems.titled(HttpStatus.CONFLICT, TITLE, DETAIL), null);
    }
}
