package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import tr.av.lawfirm.bff.common.properties.PrivacyProperties;
import tr.av.lawfirm.bff.privacy.PrivacyNoticeRepository;
import tr.av.lawfirm.bff.privacy.PrivacyNoticeService;

@ExtendWith(OutputCaptureExtension.class)
class ContactServiceTest {

    static final String NAME = "Ayşe Yılmaz";
    static final String EMAIL = "ayse.test@example.com";
    static final String PHONE = "+90 212 555 00 00";
    static final String MESSAGE = "Kira sözleşmesi hakkında görüşmek istiyorum.";
    static final Instant NOW = Instant.parse("2026-12-21T10:15:30.123456Z");

    private ContactRequestRepository repository;
    private PrivacyNoticeRepository notices;
    private ContactNotifier notifier;
    private ContactService service;

    @BeforeEach
    void setUp() {
        repository = mock(ContactRequestRepository.class);
        notices = mock(PrivacyNoticeRepository.class);
        notifier = mock(ContactNotifier.class);
        when(notices.existsByIdAndActiveTrue("2026-12")).thenReturn(true);
        when(repository.save(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(notifier.enabled()).thenReturn(true);
        when(notifier.notifyFirm(any())).thenReturn(true);
        PrivacyNoticeService privacy = new PrivacyNoticeService(notices, new PrivacyProperties("2026-12"));
        service = new ContactService(repository, privacy, notifier, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static ContactRequest valid() {
        return new ContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "2026-12", "");
    }

    static ContactRequestDocument withId(ContactRequestDocument d) {
        return new ContactRequestDocument("6766a1b2c3d4e5f601234567", d.fullName(), d.email(), d.phone(),
                d.message(), d.privacyNoticeVersion(), d.acknowledgedAt(), d.createdAt(), d.status(),
                d.notificationDueAt());
    }

    @Test
    void happyPathStoresTheRequestAndNotifiesTheFirm(CapturedOutput output) {
        service.submit(valid());

        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        ContactRequestDocument doc = stored.getValue();
        assertThat(doc.id()).isNull();
        assertThat(doc.fullName()).isEqualTo(NAME);
        assertThat(doc.email()).isEqualTo(EMAIL);
        assertThat(doc.phone()).isEqualTo(PHONE);
        assertThat(doc.message()).isEqualTo(MESSAGE);
        assertThat(doc.privacyNoticeVersion()).isEqualTo("2026-12");
        assertThat(doc.status()).isEqualTo(ContactRequestDocument.Status.NEW);
        assertThat(doc.createdAt()).isEqualTo(Instant.parse("2026-12-21T10:15:30.123Z"));
        assertThat(doc.acknowledgedAt()).isEqualTo(doc.createdAt());

        assertThat(doc.notificationDueAt()).as("pending from the first save, due after the grace period")
                .isEqualTo(doc.createdAt().plus(ContactRequestDocument.FIRST_ATTEMPT_GRACE));

        verify(notifier).notifyFirm(any());
        verify(repository).clearNotification("6766a1b2c3d4e5f601234567");
        assertThat(output).contains("contact_request.accepted id=6766a1b2c3d4e5f601234567");
        assertNoPersonalData(output);
    }

    @Test
    void blankPhoneIsStoredAsNull() {
        service.submit(new ContactRequest(NAME, EMAIL, null, MESSAGE, true, "2026-12", null));

        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        assertThat(stored.getValue().phone()).isNull();
    }

    @Test
    void filledHoneypotIsASilentSuccessThatStoresAndMailsNothing(CapturedOutput output) {
        ContactRequest bot = new ContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "1999-01", "http://spam.example");

        assertThatCode(() -> service.submit(bot)).doesNotThrowAnyException();

        verifyNoInteractions(repository, notifier, notices);
        assertThat(output).contains("contact_request.honeypot_triggered");
        assertNoPersonalData(output);
    }

    @Test
    void outdatedNoticeVersionIsA409AndNothingIsStored() {
        ContactRequest outdated = new ContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "2026-06", "");

        assertThatThrownBy(() -> service.submit(outdated))
                .isInstanceOfSatisfying(NoticeVersionMismatchException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getBody().getTitle()).isEqualTo(NoticeVersionMismatchException.TITLE);
                });
        verifyNoInteractions(repository, notifier);
    }

    @Test
    void mailFailureStillAcceptsTheStoredRequest(CapturedOutput output) {
        // WHY: real mail exceptions can quote addresses, and none of it may reach the log.
        when(notifier.notifyFirm(any())).thenThrow(new MailSendException("Invalid address " + EMAIL));

        assertThatCode(() -> service.submit(valid())).doesNotThrowAnyException();

        verify(repository).save(any());
        verify(repository, never()).clearNotification(any());
        assertThat(output).contains("contact_request.notification_failed id=6766a1b2c3d4e5f601234567")
                .contains("type=org.springframework.mail.MailSendException");
        assertNoPersonalData(output);
    }

    @Test
    void notificationsNotConfiguredStillAcceptTheRequest(CapturedOutput output) {
        when(notifier.enabled()).thenReturn(false);
        when(notifier.notifyFirm(any())).thenReturn(false);

        service.submit(valid());

        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        assertThat(stored.getValue().notificationDueAt()).isNull();
        assertThat(output).contains("contact_request.accepted").doesNotContain("notification_sent");
    }

    @Test
    void failingToClearTheSentNotificationStillAcceptsTheRequest(CapturedOutput output) {
        doThrow(new DataAccessResourceFailureException("mongo down " + EMAIL)).when(repository).clearNotification(any());

        assertThatCode(() -> service.submit(valid())).doesNotThrowAnyException();

        assertThat(output).contains("contact_request.notification_sent")
                .contains("contact_request.notification_clear_failed id=6766a1b2c3d4e5f601234567")
                .doesNotContain("contact_request.notification_failed");
        assertNoPersonalData(output);
    }

    @Test
    void storageFailurePropagatesAndNoMailIsSent() {
        doThrow(new DataAccessResourceFailureException("mongo down")).when(repository).save(any());

        assertThatThrownBy(() -> service.submit(valid())).isInstanceOf(DataAccessResourceFailureException.class);
        verify(notifier, never()).notifyFirm(any());
    }

    @Test
    void currentNoticeMissingFromMongoIsAServerErrorNotA409() {
        when(notices.existsByIdAndActiveTrue("2026-12")).thenReturn(false);

        assertThatThrownBy(() -> service.submit(valid())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(repository, notifier);
    }

    @Test
    void toStringNeverShowsPersonalData() {
        assertThat(valid().toString()).doesNotContain(NAME, EMAIL, PHONE, MESSAGE);
        assertThat(ContactRequestDocument.newRequest(valid(), NOW, true).toString()).doesNotContain(NAME, EMAIL, PHONE, MESSAGE);
    }

    static void assertNoPersonalData(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(NAME, EMAIL, PHONE, MESSAGE, "ayse");
    }
}
