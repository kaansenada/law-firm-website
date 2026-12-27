package tr.av.lawfirm.websupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RateLimitSpecTest {

    @Test
    void rateLimitParsingIsLocaleIndependent() {
        assertThat(RateLimitSpec.parse("3/1H")).isEqualTo(new RateLimitSpec(3, Duration.ofHours(1)));
        assertThat(RateLimitSpec.parse(" 20 / 30s ")).isEqualTo(new RateLimitSpec(20, Duration.ofSeconds(30)));
        assertThatIllegalArgumentException().isThrownBy(() -> RateLimitSpec.parse("5 per minute"));
    }
}
