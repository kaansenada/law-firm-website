package tr.av.lawfirm.contactservice.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import tr.av.lawfirm.contactservice.contact.ContactNotificationDelivery.Outcome;

@ExtendWith(OutputCaptureExtension.class)
class ContactNotificationRetryTest {

    private static final Instant NOW = Instant.parse("2026-12-21T10:15:30Z");
    private static final ContactRequestDocument PENDING = ContactRequestServiceTest.withId(
            ContactRequestDocument.newRequest(ContactRequestServiceTest.valid(), NOW.minusSeconds(600), true));

    private final ContactRequestRepository repository = mock(ContactRequestRepository.class);
    private final ContactNotificationDelivery delivery = mock(ContactNotificationDelivery.class);
    private final ContactNotifier notifier = mock(ContactNotifier.class);
    private final ContactNotificationRetry retry = new ContactNotificationRetry(repository, delivery, notifier,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(notifier.enabled()).thenReturn(true);
        when(repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(NOW))
                .thenReturn(Optional.of(PENDING::id));
        when(repository.findById(PENDING.id())).thenReturn(Optional.of(PENDING));
    }

    @Test
    void aBatchIsBounded() {
        when(delivery.deliver(any())).thenReturn(Outcome.DONE);

        retry.retryPending();

        verify(delivery, times(ContactNotificationRetry.BATCH_SIZE)).deliver(PENDING);
        verify(repository, never()).postponeNotification(any(), any());
    }

    @Test
    void aServerFailureEndsTheBatchAndMovesTheRequestToTheNextRun() {
        when(delivery.deliver(any())).thenReturn(Outcome.SERVER_UNAVAILABLE);

        retry.retryPending();

        verify(delivery, times(1)).deliver(PENDING);
        verify(repository).postponeNotification(PENDING.id(), NOW.plusMillis(1));
    }

    @Test
    void nothingIsReadWhenNotificationsAreDisabled() {
        when(notifier.enabled()).thenReturn(false);

        retry.retryPending();

        verifyNoInteractions(repository, delivery);
    }

    @Test
    void aDatabaseFailureIsLoggedByTypeOnly(CapturedOutput output) {
        when(repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(NOW))
                .thenThrow(new DataAccessResourceFailureException("mongo down " + ContactRequestServiceTest.EMAIL));

        assertThatCode(retry::retryPending).doesNotThrowAnyException();

        assertThat(output).contains("contact_request.notification_retry_failed type="
                + DataAccessResourceFailureException.class.getName());
        ContactRequestServiceTest.assertNoPersonalData(output);
    }
}
