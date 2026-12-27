package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ServiceTokensTest {

    @Test
    void thirtyTwoPrintableAsciiCharactersAreEnough() {
        assertThat(ServiceTokens.isStrong("0123456789abcdef0123456789abcdef")).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"0123456789abcdef0123456789abcde", "0123456789abcdef 0123456789abcdef",
            "ışık-0123456789abcdef0123456789abcdef"})
    void shortSpacedOrNonAsciiValuesAreRefused(String token) {
        assertThat(ServiceTokens.isStrong(token)).isFalse();
    }
}
