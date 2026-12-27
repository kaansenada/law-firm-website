package tr.av.lawfirm.contactservice.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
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
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tr.av.lawfirm.contactservice.common.properties.PrivacyProperties;
import tr.av.lawfirm.contactservice.privacy.PrivacyNoticeService;

@ExtendWith(OutputCaptureExtension.class)
class ContactRequestServiceTest {

    static final String NAME = "Ayşe Yılmaz";
    static final String EMAIL = "ayse.test@example.com";
    static final String PHONE = "+90 212 555 00 00";
    static final String MESSAGE = "Kira sözleşmesi hakkında görüşmek istiyorum.";
    static final Instant NOW = Instant.parse("2026-12-21T10:15:30.123456Z");

    private ContactRequestRepository repository;
    private ContactNotifier notifier;
    private ContactNotificationDelivery delivery;
    private ContactRequestService service;

    @BeforeEach
    void setUp() {
        repository = mock(ContactRequestRepository.class);
        notifier = mock(ContactNotifier.class);
        delivery = mock(ContactNotificationDelivery.class);
        when(repository.save(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(notifier.enabled()).thenReturn(true);
        PrivacyNoticeService privacy = new PrivacyNoticeService(new PrivacyProperties("2026-12"));
        service = new ContactRequestService(repository, mock(MongoTemplate.class), privacy, notifier, delivery,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static NewContactRequest valid() {
        return new NewContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "2026-12");
    }

    static ContactRequestDocument withId(ContactRequestDocument d) {
        return new ContactRequestDocument("6766a1b2c3d4e5f601234567", d.fullName(), d.email(), d.phone(),
                d.message(), d.privacyNoticeVersion(), d.acknowledgedAt(), d.createdAt(), d.status(),
                d.notificationDueAt());
    }

    @Test
    void happyPathStoresTheRequestAndNotifiesTheFirm(CapturedOutput output) {
        assertThat(service.store(valid())).isEqualTo("6766a1b2c3d4e5f601234567");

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

        verify(delivery).deliverInBackground(withId(doc));
        assertThat(output).contains("contact_request.accepted id=6766a1b2c3d4e5f601234567");
        assertNoPersonalData(output);
    }

    @Test
    void outdatedNoticeVersionIsA409AndNothingIsStored() {
        NewContactRequest outdated = new NewContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "2026-06");

        assertThatThrownBy(() -> service.store(outdated))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verifyNoInteractions(repository, delivery);
    }

    @Test
    void notificationsNotConfiguredStillAcceptTheRequest(CapturedOutput output) {
        when(notifier.enabled()).thenReturn(false);

        service.store(valid());

        ArgumentCaptor<ContactRequestDocument> stored = ArgumentCaptor.forClass(ContactRequestDocument.class);
        verify(repository).save(stored.capture());
        assertThat(stored.getValue().notificationDueAt()).isNull();
        verifyNoInteractions(delivery);
        assertThat(output).contains("contact_request.accepted");
    }

    @Test
    void storageFailurePropagatesAndNoMailIsSent() {
        doThrow(new DataAccessResourceFailureException("mongo down")).when(repository).save(any());

        assertThatThrownBy(() -> service.store(valid())).isInstanceOf(DataAccessResourceFailureException.class);
        verifyNoInteractions(delivery);
    }

    @Test
    void toStringNeverShowsPersonalData() {
        ContactRequestDocument stored = ContactRequestDocument.newRequest(valid(), NOW, true);
        ContactRequestPage page = new ContactRequestPage(java.util.List.of(ContactRequestDetail.of(stored)), 1);

        assertThat(valid().toString() + stored + page).doesNotContain(NAME, EMAIL, PHONE, MESSAGE);
    }

    static void assertNoPersonalData(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(NAME, EMAIL, PHONE, MESSAGE, "ayse");
    }
}
