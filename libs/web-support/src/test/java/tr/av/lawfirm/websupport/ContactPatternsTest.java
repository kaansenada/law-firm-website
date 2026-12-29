package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactPatternsTest {

    @ParameterizedTest
    @ValueSource(strings = {"a@b.co", "a@.b.c", "a@b..c", "a@b.c."})
    void anAddressWithADotInsideTheDomainMatches(String address) {
        assertThat(address).matches(ContactPatterns.EMAIL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a@b", "a@.b", "a@b.", "a@@b.co", "a b@c.co"})
    void anAddressWithoutOneDoesNot(String address) {
        assertThat(address).doesNotMatch(ContactPatterns.EMAIL);
    }

    @Test
    void aHostileAddressIsRefusedQuickly() {
        String hostile = "a@" + ".".repeat(64_000) + "@";

        assertTimeoutPreemptively(Duration.ofSeconds(1),
                () -> assertThat(Pattern.matches(ContactPatterns.EMAIL, hostile)).isFalse());
    }
}
