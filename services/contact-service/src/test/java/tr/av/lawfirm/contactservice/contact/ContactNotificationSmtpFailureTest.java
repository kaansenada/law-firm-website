package tr.av.lawfirm.contactservice.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import tr.av.lawfirm.contactservice.common.properties.ContactProperties;
import tr.av.lawfirm.contactservice.contact.ContactNotificationDelivery.Outcome;

@ExtendWith(OutputCaptureExtension.class)
class ContactNotificationSmtpFailureTest {

    private static final ContactRequestDocument SAVED = ContactRequestServiceTest.withId(
            ContactRequestDocument.newRequest(ContactRequestServiceTest.valid(), ContactRequestServiceTest.NOW, true));

    @ParameterizedTest
    @ValueSource(strings = {"MAIL", "RCPT", "DATA", SmtpTestServer.BODY_START, SmtpTestServer.BODY_END})
    void aConnectionClosedCleanlyDuringTheSendIsAServerFailure(String step) throws IOException {
        assertThat(outcomeWhenServerAnswers(step, SmtpTestServer.HANG_UP)).isEqualTo(Outcome.SERVER_UNAVAILABLE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAIL", "RCPT", "DATA", SmtpTestServer.BODY_END})
    void aRejectedMailIsRetriedLaterWithoutLoggingTheServerReply(String step, CapturedOutput output)
            throws IOException {
        assertThat(outcomeWhenServerAnswers(step, "550 rejected " + ContactRequestServiceTest.EMAIL))
                .isEqualTo(Outcome.RETRY_LATER);

        assertThat(output).contains("contact_request.notification_failed id=" + SAVED.id());
        ContactRequestServiceTest.assertNoPersonalData(output);
    }

    private static Outcome outcomeWhenServerAnswers(String step, String reply) throws IOException {
        try (SmtpTestServer server = new SmtpTestServer(step, reply)) {
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(server.host());
            sender.setPort(server.port());
            sender.getJavaMailProperties().setProperty("mail.smtp.timeout", "5000");
            ContactNotifier notifier = new ContactNotifier(sender, new ContactProperties(
                    365, "office@example.com", "website@example.com", Duration.ofMinutes(5)));
            return new ContactNotificationDelivery(notifier, mock(ContactRequestRepository.class),
                    Clock.systemUTC(), Runnable::run).deliver(SAVED);
        }
    }
}
