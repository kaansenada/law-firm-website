package tr.av.lawfirm.contactservice.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import tr.av.lawfirm.contactservice.contact.ContactNotificationDelivery.Outcome;

@ExtendWith(OutputCaptureExtension.class)
class ContactNotificationDeliveryTest {

    private static final Instant CREATED = Instant.parse("2026-12-21T10:15:30Z");
    private static final ContactRequestDocument SAVED = ContactRequestServiceTest.withId(
            ContactRequestDocument.newRequest(ContactRequestServiceTest.valid(), CREATED, true));

    private final ContactNotifier notifier = mock(ContactNotifier.class);
    private final ContactRequestRepository repository = mock(ContactRequestRepository.class);
    private final Clock clock = mock(Clock.class);
    private final List<Runnable> queue = new ArrayList<>();
    private final ContactNotificationDelivery delivery = deliveryWith(queue::add);

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(CREATED);
    }

    @Test
    void theCallerNeverWaitsForTheMail() {
        delivery.deliverInBackground(SAVED);
        verifyNoInteractions(notifier);

        queue.getFirst().run();
        verify(notifier).notifyFirm(SAVED);
        verify(repository).clearNotification(SAVED.id());
    }

    @Test
    void aRejectedTaskLeavesTheRequestToTheScheduledRetry(CapturedOutput output) {
        ContactNotificationDelivery full = deliveryWith(task -> {
            throw new TaskRejectedException("full");
        });

        assertThatCode(() -> full.deliverInBackground(SAVED)).doesNotThrowAnyException();

        verifyNoInteractions(notifier, repository);
        assertThat(output).contains("contact_request.notification_deferred id=" + SAVED.id() + " reason=REJECTED");
    }

    @Test
    void aTaskThatWaitedTooLongIsLeftToTheRetrySoTheMailIsNotSentTwice() {
        delivery.deliverInBackground(SAVED);
        when(clock.instant()).thenReturn(CREATED.plus(ContactNotificationDelivery.MAX_QUEUE_WAIT).plusMillis(1));

        queue.getFirst().run();

        verifyNoInteractions(notifier, repository);
    }

    @Test
    void onlyAConnectionTimeoutOrLoginFailureCountsAsServerFailure(CapturedOutput output) {
        assertThat(outcomeOf(new MailSendException("down " + ContactRequestServiceTest.EMAIL, new ConnectException())))
                .isEqualTo(Outcome.SERVER_UNAVAILABLE);
        assertThat(outcomeOf(new MailAuthenticationException(new AuthenticationFailedException())))
                .isEqualTo(Outcome.SERVER_UNAVAILABLE);
        assertThat(outcomeOf(new MailSendException(Map.of(SAVED,
                new MessagingException("Exception reading response", new SocketTimeoutException())))))
                .as("a server that stalls during the send").isEqualTo(Outcome.SERVER_UNAVAILABLE);
        assertThat(outcomeOf(new MailSendException(Map.of(SAVED, new SendFailedException(ContactRequestServiceTest.EMAIL)))))
                .isEqualTo(Outcome.RETRY_LATER);
        assertThat(outcomeOf(new NullPointerException())).as("a document with a missing field")
                .isEqualTo(Outcome.RETRY_LATER);

        verify(repository, never()).clearNotification(any());
        assertThat(output)
                .contains("notification_failed id=" + SAVED.id()
                        + " type=org.springframework.mail.MailSendException<-java.net.ConnectException")
                .contains("MailAuthenticationException<-jakarta.mail.AuthenticationFailedException");
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    @Test
    void failingToClearASentNotificationIsLoggedAndRetried(CapturedOutput output) {
        doThrow(new DataAccessResourceFailureException("mongo down " + ContactRequestServiceTest.EMAIL))
                .when(repository).clearNotification(any());

        assertThat(delivery.deliver(SAVED)).isEqualTo(Outcome.RETRY_LATER);

        assertThat(output).contains("contact_request.notification_sent")
                .contains("contact_request.notification_clear_failed id=" + SAVED.id())
                .doesNotContain("contact_request.notification_failed");
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    private Outcome outcomeOf(RuntimeException failure) {
        doThrow(failure).when(notifier).notifyFirm(any());
        return delivery.deliver(SAVED);
    }

    private ContactNotificationDelivery deliveryWith(Executor executor) {
        return new ContactNotificationDelivery(notifier, repository, clock, executor);
    }
}
