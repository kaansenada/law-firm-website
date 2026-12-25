package tr.av.lawfirm.bff.contact;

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

@ExtendWith(OutputCaptureExtension.class)
class ContactNotificationRetryTest {

    private static final Instant NOW = Instant.parse("2026-12-21T10:15:30Z");
    private static final ContactRequestDocument PENDING = ContactServiceTest.withId(
            ContactRequestDocument.newRequest(ContactServiceTest.valid(), NOW.minusSeconds(600), true));

    private final ContactRequestRepository repository = mock(ContactRequestRepository.class);
    private final ContactService service = mock(ContactService.class);
    private final ContactNotifier notifier = mock(ContactNotifier.class);
    private final ContactNotificationRetry retry = new ContactNotificationRetry(repository, service, notifier,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(notifier.enabled()).thenReturn(true);
        when(repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(NOW))
                .thenReturn(Optional.of(PENDING));
    }

    @Test
    void aBatchIsBounded() {
        when(service.deliverNotification(any())).thenReturn(true);

        retry.retryPending();

        verify(service, times(ContactNotificationRetry.BATCH_SIZE)).deliverNotification(PENDING);
        verify(repository, never()).postponeNotification(any(), any());
    }

    @Test
    void theFirstFailureEndsTheBatchAndMovesTheRequestToTheBackOfTheQueue() {
        when(service.deliverNotification(any())).thenReturn(false);

        retry.retryPending();

        verify(service, times(1)).deliverNotification(PENDING);
        verify(repository).postponeNotification(PENDING.id(), NOW);
    }

    @Test
    void nothingIsReadWhenNotificationsAreDisabled() {
        when(notifier.enabled()).thenReturn(false);

        retry.retryPending();

        verifyNoInteractions(repository, service);
    }

    @Test
    void aDatabaseFailureIsLoggedByTypeOnly(CapturedOutput output) {
        when(repository.findFirstByNotificationDueAtLessThanEqualOrderByNotificationDueAtAsc(NOW))
                .thenThrow(new DataAccessResourceFailureException("mongo down " + ContactServiceTest.EMAIL));

        assertThatCode(retry::retryPending).doesNotThrowAnyException();

        assertThat(output).contains("contact_request.notification_retry_failed type="
                + DataAccessResourceFailureException.class.getName());
        ContactServiceTest.assertNoPersonalData(output);
    }
}
