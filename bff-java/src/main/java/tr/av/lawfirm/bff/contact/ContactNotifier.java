package tr.av.lawfirm.bff.contact;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;
import tr.av.lawfirm.bff.common.properties.ContactProperties;

// WHY: the body carries personal data so the firm can answer; the subject never does.
@Component
@EnableConfigurationProperties(ContactProperties.class)
public class ContactNotifier {

    private static final Logger log = LoggerFactory.getLogger(ContactNotifier.class);

    static final String SUBJECT = "Web sitesinden yeni iletişim talebi";
    private static final Locale TR = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter TIME = DateTimeFormatter
            .ofPattern("d MMMM yyyy HH:mm", TR)
            .withZone(ZoneId.of("Europe/Istanbul"));

    private final MailSender mailSender;
    private final ContactProperties properties;

    public ContactNotifier(MailSender mailSender, ContactProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
        if (!properties.notificationEnabled()) {
            log.warn("contact_request.notification_disabled reason=CONTACT_NOTIFY_TO_not_set");
        }
    }

    public boolean enabled() {
        return properties.notificationEnabled();
    }

    public boolean notifyFirm(ContactRequestDocument request) {
        if (!enabled()) {
            return false;
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(properties.mailFrom());
        mail.setTo(properties.notifyTo());
        mail.setReplyTo(request.email());
        mail.setSubject(SUBJECT);
        mail.setText(body(request));
        mailSender.send(mail);
        return true;
    }

    static String body(ContactRequestDocument request) {
        return """
                Web sitesindeki iletişim formundan yeni bir talep geldi.

                Ad Soyad: %s
                E-posta: %s
                Telefon: %s
                Tarih: %s
                Aydınlatma metni sürümü: %s
                Kayıt no: %s

                Mesaj:
                %s

                --
                Bu e-posta kişisel veri içerir. Talep, saklama süresi sonunda sistemden otomatik silinir.
                """.formatted(
                request.fullName(),
                request.email(),
                request.phone() == null ? "-" : request.phone(),
                TIME.format(request.createdAt()),
                request.privacyNoticeVersion(),
                request.id(),
                request.message());
    }
}
