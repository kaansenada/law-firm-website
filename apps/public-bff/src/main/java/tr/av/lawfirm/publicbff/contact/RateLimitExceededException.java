package tr.av.lawfirm.publicbff.contact;

import tr.av.lawfirm.websupport.TooManyRequestsException;

public class RateLimitExceededException extends TooManyRequestsException {

    static final String TITLE = "Çok fazla istek";
    static final String DETAIL = "Kısa sürede çok fazla mesaj gönderildi. Lütfen bir süre sonra tekrar deneyiniz.";

    public RateLimitExceededException(long retryAfterSeconds) {
        super(retryAfterSeconds, TITLE, DETAIL);
    }
}
