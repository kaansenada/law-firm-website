package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import tr.av.lawfirm.publicbff.common.properties.ContactProperties;

class ContactNotifierTest {

    private final MailSender mailSender = mock(MailSender.class);

    private final ContactNotifier notifier = new ContactNotifier(mailSender,
            new ContactProperties(365, "5/10m", "office@example.com", "website@example.com", Duration.ofMinutes(5)));

    private static ContactRequestDocument storedFrom(String email) {
        return new ContactRequestDocument("6766a1b2c3d4e5f601234567",
                "Ayşe Yılmaz", email, null, "Kira sözleşmesi hakkında görüşmek istiyorum.",
                "2026-12", Instant.parse("2026-12-21T10:15:30Z"), Instant.parse("2026-12-21T10:15:30Z"),
                ContactRequestDocument.Status.NEW, null);
    }

    @Test
    void sendsAPlainTextMailWithTheRequestAndNoPersonalDataInTheSubject() {
        SimpleMailMessage mail = mailFor("ayse.test@example.com");

        assertThat(notifier.enabled()).isTrue();
        assertThat(mail.getFrom()).isEqualTo("website@example.com");
        assertThat(mail.getTo()).containsExactly("office@example.com");
        assertThat(mail.getReplyTo()).isEqualTo("ayse.test@example.com");
        assertThat(mail.getSubject()).isEqualTo(ContactNotifier.SUBJECT).doesNotContain("Ayşe");
        assertThat(mail.getText())
                .contains("Ad Soyad: Ayşe Yılmaz", "E-posta: ayse.test@example.com", "Telefon: -",
                        "Kira sözleşmesi", "Kayıt no: 6766a1b2c3d4e5f601234567", "2026-12")
                .contains("21 Aralık 2026 13:15");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a@x_y.com", "ayşe@example.com"})
    void anAddressTheMailHeaderCannotCarryIsOnlyInTheBody(String email) {
        SimpleMailMessage mail = mailFor(email);

        assertThat(mail.getReplyTo()).isNull();
        assertThat(mail.getText()).contains("E-posta: " + email);
    }

    @Test
    void isDisabledWithoutARecipient() {
        ContactProperties noRecipient = new ContactProperties(365, "5/10m", "", "", Duration.ofMinutes(5));

        assertThat(new ContactNotifier(mailSender, noRecipient).enabled()).isFalse();
    }

    private SimpleMailMessage mailFor(String email) {
        notifier.notifyFirm(storedFrom(email));
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        return sent.getValue();
    }
}
