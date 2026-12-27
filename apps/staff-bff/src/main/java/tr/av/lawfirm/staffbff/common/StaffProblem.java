package tr.av.lawfirm.staffbff.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import tr.av.lawfirm.websupport.Problems;

public enum StaffProblem {

    NOT_LOGGED_IN(HttpStatus.UNAUTHORIZED, "Oturum açmanız gerekiyor",
            "Oturumunuz yok veya süresi dolmuş. Lütfen tekrar giriş yapınız."),
    REFUSED(HttpStatus.FORBIDDEN, "İstek reddedildi",
            "Güvenlik doğrulaması başarısız oldu. Lütfen sayfayı yenileyip tekrar deneyiniz."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Mesaj bulunamadı",
            "Bu mesaj artık yok. Saklama süresi dolduğu için silinmiş olabilir.");

    private final HttpStatus status;
    private final String title;
    private final String detail;

    StaffProblem(HttpStatus status, String title, String detail) {
        this.status = status;
        this.title = title;
        this.detail = detail;
    }

    public ProblemDetail body() {
        return Problems.titled(status, title, detail);
    }
}
