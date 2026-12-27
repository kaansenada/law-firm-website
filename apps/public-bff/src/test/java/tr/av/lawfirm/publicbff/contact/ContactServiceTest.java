package tr.av.lawfirm.publicbff.contact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ContactServiceTest {

    static final String NAME = "Ayşe Yılmaz";
    static final String EMAIL = "ayse.test@example.com";
    static final String PHONE = "+90 212 555 00 00";
    static final String MESSAGE = "Kira sözleşmesi hakkında görüşmek istiyorum.";

    private final ContactServiceClient client = mock(ContactServiceClient.class);
    private final ContactService service = new ContactService(client);

    static ContactRequest valid() {
        return new ContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "2026-12", "");
    }

    @Test
    void aVisitorsRequestIsForwarded(CapturedOutput output) {
        service.submit(valid());

        verify(client).submit(valid());
        assertThat(output).contains("contact_request.forwarded");
        assertNoPersonalData(output);
    }

    @Test
    void filledHoneypotIsASilentSuccessThatForwardsNothing(CapturedOutput output) {
        ContactRequest bot = new ContactRequest(NAME, EMAIL, PHONE, MESSAGE, true, "1999-01", "http://spam.example");

        assertThatCode(() -> service.submit(bot)).doesNotThrowAnyException();

        verifyNoInteractions(client);
        assertThat(output).contains("contact_request.honeypot_triggered");
        assertNoPersonalData(output);
    }

    @Test
    void aForwardingFailureReachesTheCaller() {
        doThrow(new ContactNotForwardedException()).when(client).submit(valid());

        assertThatThrownBy(() -> service.submit(valid())).isInstanceOf(ContactNotForwardedException.class);
    }

    @Test
    void toStringNeverShowsPersonalData() {
        String text = valid().toString() + ContactServiceClient.Submission.from(valid());

        assertThat(text).doesNotContain(NAME, EMAIL, PHONE, MESSAGE);
    }

    static void assertNoPersonalData(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(NAME, EMAIL, PHONE, MESSAGE, "ayse");
    }
}
