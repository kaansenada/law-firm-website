package tr.av.lawfirm.staffbff.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tr.av.lawfirm.staffbff.common.properties.StaffAccountProperties;

class StaffAccountTest {

    @Test
    void theHashIsCheckedEvenWhenTheNameIsWrong() {
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.matches(any(), any())).thenReturn(true);
        StaffAccount account = new StaffAccount(new StaffAccountProperties("name", "hash"), encoder);

        assertThat(account.accepts(new Credentials("other", "password"))).isFalse();

        verify(encoder).matches("password", "hash");
    }

    @ParameterizedTest
    @ValueSource(strings = {"$2a", "$2b", "$2y"})
    void eachAcceptedHashFormLogsIn(String version) {
        // WHY: the three forms differ only in their label for a password like this one.
        String hash = version + new BCryptPasswordEncoder(10).encode("test-only").substring(3);
        StaffAccount account = new StaffAccount(new StaffAccountProperties("name", hash), new BCryptPasswordEncoder());

        assertThat(account.accepts(new Credentials("name", "test-only"))).isTrue();
    }

    @Test
    void toStringHidesBothFields() {
        assertThat(new Credentials("secret-name", "secret-password").toString()).doesNotContain("secret");
    }
}
