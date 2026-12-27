package tr.av.lawfirm.publicbff.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.SendFailedException;
import java.net.ConnectException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

class ExceptionTypesTest {

    @Test
    void listsTheCausesByClassNameWithoutTheirMessages() {
        Exception refused = new MailSendException("to ayse@example.com", new ConnectException("ayse@example.com"));

        assertThat(ExceptionTypes.chain(refused))
                .isEqualTo("org.springframework.mail.MailSendException<-java.net.ConnectException");
    }

    @Test
    void showsWhyTheServerRejectedOneMail() {
        Exception rejected = new MailSendException(Map.of("mail", new SendFailedException("ayse@example.com")));

        assertThat(ExceptionTypes.chain(rejected))
                .isEqualTo("org.springframework.mail.MailSendException<-jakarta.mail.SendFailedException");
    }

    @Test
    void aLoopingCauseChainEnds() {
        Exception first = new IllegalStateException();
        first.initCause(new IllegalArgumentException(first));

        assertThat(ExceptionTypes.chain(first).split("<-")).hasSize(10);
    }
}
