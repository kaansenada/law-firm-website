package tr.av.lawfirm.websupport;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

// WHY: the framework words its own errors in English and may quote the request, so only the status is taken from it.
final class FrameworkProblems {

    private FrameworkProblems() {
    }

    static ProblemDetail forStatus(HttpStatusCode status) {
        return switch (HttpStatus.resolve(status.value())) {
            case BAD_REQUEST -> Problems.titled(status, ApiExceptionHandler.VALIDATION_TITLE,
                    "İstek işlenemedi. Lütfen gönderdiğiniz bilgileri kontrol ediniz.");
            case NOT_FOUND -> Problems.titled(status, "Adres bulunamadı", "İstenen adres bulunamadı.");
            case METHOD_NOT_ALLOWED -> Problems.titled(status, "İşlem desteklenmiyor",
                    "Bu adres, kullanılan istek yöntemini desteklemiyor.");
            case NOT_ACCEPTABLE -> Problems.titled(status, "Yanıt biçimi desteklenmiyor",
                    "Yanıt yalnızca JSON biçiminde verilebilir.");
            case null, default -> status.is4xxClientError()
                    ? Problems.titled(status, "İstek karşılanamadı",
                            "İsteğiniz işlenemedi. Lütfen kontrol edip tekrar deneyiniz.")
                    : Problems.titled(status, ApiExceptionHandler.INTERNAL_TITLE, ApiExceptionHandler.INTERNAL_DETAIL);
        };
    }
}
