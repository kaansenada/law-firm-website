package tr.av.lawfirm.staffbff.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import tr.av.lawfirm.websupport.Problems;
import tr.av.lawfirm.websupport.TooManyRequestsException;

public enum StaffProblem {

    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "Giriş yapılamadı", "Kullanıcı adı veya şifre hatalı."),
    TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "Çok fazla istek",
            "Kısa sürede çok fazla giriş denemesi yapıldı. Lütfen bir süre sonra tekrar deneyiniz."),
    NOT_LOGGED_IN(HttpStatus.UNAUTHORIZED, "Oturum açmanız gerekiyor",
            "Oturumunuz yok veya süresi dolmuş. Lütfen tekrar giriş yapınız."),
    REFUSED(HttpStatus.FORBIDDEN, "İstek reddedildi",
            "Güvenlik doğrulaması başarısız oldu. Lütfen sayfayı yenileyip tekrar deneyiniz."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Mesaj bulunamadı",
            "Bu mesaj artık yok. Saklama süresi dolduğu için silinmiş olabilir."),
    UNAVAILABLE(HttpStatus.BAD_GATEWAY, "Mesajlara ulaşılamıyor",
            "Mesaj servisi yanıt vermiyor. Lütfen daha sonra tekrar deneyiniz.");

    private final HttpStatus status;
    private final String title;
    private final String detail;

    StaffProblem(HttpStatus status, String title, String detail) {
        this.status = status;
        this.title = title;
        this.detail = detail;
    }

    public TooManyRequestsException retryAfter(long seconds) {
        return new TooManyRequestsException(seconds, title, detail);
    }

    public ErrorResponseException failure() {
        return new ErrorResponseException(status, body(), null);
    }

    public ProblemDetail body() {
        return Problems.titled(status, title, detail);
    }
}
