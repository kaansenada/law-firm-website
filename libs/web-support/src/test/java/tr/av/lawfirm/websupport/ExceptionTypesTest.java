package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import org.junit.jupiter.api.Test;

class ExceptionTypesTest {

    @Test
    void listsTheCausesByClassNameWithoutTheirMessages() {
        Exception refused = new IllegalStateException("to ayse@example.com", new ConnectException("ayse@example.com"));

        assertThat(ExceptionTypes.chain(refused))
                .isEqualTo("java.lang.IllegalStateException<-java.net.ConnectException");
    }

    @Test
    void aLoopingCauseChainEnds() {
        Exception first = new IllegalStateException();
        first.initCause(new IllegalArgumentException(first));

        assertThat(ExceptionTypes.chain(first).split("<-")).hasSize(10);
    }
}
