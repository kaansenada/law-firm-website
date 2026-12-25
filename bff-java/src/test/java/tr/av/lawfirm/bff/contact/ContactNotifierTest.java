package tr.av.lawfirm.bff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import tr.av.lawfirm.bff.common.properties.ContactProperties;

class ContactNotifierTest {

    private final MailSender mailSender = mock(MailSender.class);

    private static final ContactRequestDocument STORED = new ContactRequestDocument("6766a1b2c3d4e5f601234567",
            "Ayşe Yılmaz", "ayse.test@example.com", null, "Kira sözleşmesi hakkında görüşmek istiyorum.",
            "2026-12", Instant.parse("2026-12-21T10:15:30Z"), Instant.parse("2026-12-21T10:15:30Z"),
            ContactRequestDocument.Status.NEW, null);

    @Test
    void sendsAPlainTextMailWithTheRequestAndNoPersonalDataInTheSubject() {
        ContactNotifier notifier = new ContactNotifier(mailSender,
                new ContactProperties(365, "5/10m", "office@example.com", "website@example.com", Duration.ofMinutes(5)));

        assertThat(notifier.enabled()).isTrue();
        assertThat(notifier.notifyFirm(STORED)).isTrue();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        SimpleMailMessage mail = sent.getValue();
        assertThat(mail.getFrom()).isEqualTo("website@example.com");
        assertThat(mail.getTo()).containsExactly("office@example.com");
        assertThat(mail.getReplyTo()).isEqualTo("ayse.test@example.com");
        assertThat(mail.getSubject()).isEqualTo(ContactNotifier.SUBJECT).doesNotContain("Ayşe");
        assertThat(mail.getText())
                .contains("Ad Soyad: Ayşe Yılmaz", "E-posta: ayse.test@example.com", "Telefon: -",
                        "Kira sözleşmesi", "Kayıt no: 6766a1b2c3d4e5f601234567", "2026-12")
                .contains("21 Aralık 2026 13:15");
    }

    @Test
    void sendsNothingWhenNoRecipientIsConfigured() {
        ContactNotifier notifier = new ContactNotifier(mailSender, new ContactProperties(365, "5/10m", "", "", Duration.ofMinutes(5)));

        assertThat(notifier.enabled()).isFalse();
        assertThat(notifier.notifyFirm(STORED)).isFalse();
        verifyNoInteractions(mailSender);
    }
}
