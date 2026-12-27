package tr.av.lawfirm.contactservice.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.SendFailedException;
import java.net.ConnectException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

class MailFailuresTest {

    @Test
    void listsTheCausesByClassNameWithoutTheirMessages() {
        Exception refused = new MailSendException("to ayse@example.com", new ConnectException("ayse@example.com"));

        assertThat(MailFailures.types(refused))
                .isEqualTo("org.springframework.mail.MailSendException<-java.net.ConnectException");
    }

    @Test
    void showsWhyTheServerRejectedOneMail() {
        Exception rejected = new MailSendException(Map.of("mail", new SendFailedException("ayse@example.com")));

        assertThat(MailFailures.types(rejected))
                .isEqualTo("org.springframework.mail.MailSendException<-jakarta.mail.SendFailedException");
    }
}
