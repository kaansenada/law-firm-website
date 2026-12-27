package tr.av.lawfirm.contactservice.contact;

import tr.av.lawfirm.contactservice.common.MailFailures;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.stereotype.Component;

@Component
public class ContactNotificationDelivery {

    private static final Logger log = LoggerFactory.getLogger(ContactNotificationDelivery.class);

    // WHY: a send can take over a minute, so a later start could still be running when the scheduled retry takes over.
    static final Duration MAX_QUEUE_WAIT = Duration.ofSeconds(30);

    // WHY: Angus Mail reports a cleanly closed connection with this return code instead of an IOException.
    private static final int NO_SMTP_REPLY = -1;

    enum Outcome { DONE, RETRY_LATER, SERVER_UNAVAILABLE }

    private final ContactNotifier notifier;
    private final ContactRequestRepository repository;
    private final Clock clock;
    private final Executor executor;

    public ContactNotificationDelivery(ContactNotifier notifier, ContactRequestRepository repository, Clock clock,
            @Qualifier(ContactNotificationScheduling.MAIL_EXECUTOR) Executor executor) {
        this.notifier = notifier;
        this.repository = repository;
        this.clock = clock;
        this.executor = executor;
    }

    public void deliverInBackground(ContactRequestDocument saved) {
        try {
            executor.execute(() -> deliverUnlessLate(saved));
        } catch (RejectedExecutionException ex) {
            log.warn("contact_request.notification_deferred id={} reason=REJECTED", saved.id());
        }
    }

    private void deliverUnlessLate(ContactRequestDocument saved) {
        if (clock.instant().isAfter(saved.createdAt().plus(MAX_QUEUE_WAIT))) {
            log.warn("contact_request.notification_deferred id={} reason=WAITED_TOO_LONG", saved.id());
            return;
        }
        deliver(saved);
    }

    Outcome deliver(ContactRequestDocument saved) {
        try {
            notifier.notifyFirm(saved);
        } catch (RuntimeException ex) {
            // WHY: the request is already stored and stays pending, so the scheduled retry sends the mail later.
            log.warn("contact_request.notification_failed id={} type={}", saved.id(), MailFailures.types(ex));
            return isServerFailure(ex) ? Outcome.SERVER_UNAVAILABLE : Outcome.RETRY_LATER;
        }
        log.info("contact_request.notification_sent id={}", saved.id());
        try {
            repository.clearNotification(saved.id());
            return Outcome.DONE;
        } catch (RuntimeException ex) {
            // WHY: the mail is out; the retry may send a duplicate, which is accepted.
            log.warn("contact_request.notification_clear_failed id={} type={}", saved.id(), MailFailures.types(ex));
            return Outcome.RETRY_LATER;
        }
    }

    // WHY: JavaMailSenderImpl sets a cause when connecting fails; a timeout or drop during the send is an IOException behind the message exceptions.
    private static boolean isServerFailure(RuntimeException ex) {
        return ex instanceof MailAuthenticationException
                || (ex instanceof MailSendException
                        && (ex.getCause() != null || MailFailures.anyMatches(ex, ContactNotificationDelivery::isLostConnection)));
    }

    private static boolean isLostConnection(Throwable failure) {
        return switch (failure) {
            case IOException io -> true;
            case SMTPSendFailedException rejected -> rejected.getReturnCode() == NO_SMTP_REPLY;
            case SMTPAddressFailedException rejected -> rejected.getReturnCode() == NO_SMTP_REPLY;
            default -> false;
        };
    }
}
