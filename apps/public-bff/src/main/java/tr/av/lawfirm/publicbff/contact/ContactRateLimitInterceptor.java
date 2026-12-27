package tr.av.lawfirm.publicbff.contact;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tr.av.lawfirm.websupport.RateLimitInterceptor;
import tr.av.lawfirm.websupport.RateLimiter;

class ContactRateLimitInterceptor extends RateLimitInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ContactRateLimitInterceptor.class);

    ContactRateLimitInterceptor(RateLimiter limiter) {
        super(limiter);
    }

    @Override
    protected RateLimitExceededException refusal(long retryAfterSeconds) {
        // WHY: no IP address in the log; it is personal data under KVKK.
        log.info("contact_request.rate_limited retry_after_s={}", retryAfterSeconds);
        return new RateLimitExceededException(retryAfterSeconds);
    }
}
