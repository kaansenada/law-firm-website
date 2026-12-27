package tr.av.lawfirm.contactservice.common.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;

@ExtendWith(OutputCaptureExtension.class)
class CallerTokenPropertiesTest {

    private static final String SECRET = "secret-value-0123456789-0123456789";
    private static final String OTHER = "other-value-0123456789-0123456789x";

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CallerTokenProperties.class)
    static class TokensOnly {
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "-, " + OTHER + ", CONTACT_SERVICE_PUBLIC_TOKEN needs",
            SECRET + ", -, CONTACT_SERVICE_STAFF_TOKEN needs",
            "secret-value-too-short, " + OTHER + ", CONTACT_SERVICE_PUBLIC_TOKEN needs",
            SECRET + ", secret-value with spaces 0123456789 0123456789, CONTACT_SERVICE_STAFF_TOKEN needs",
            "secret-value-ışık-0123456789-0123456789, " + OTHER + ", CONTACT_SERVICE_PUBLIC_TOKEN needs",
            SECRET + ", " + SECRET + ", must differ"})
    void startupStopsAndSaysWhyWithoutPrintingAToken(String publicToken, String staffToken, String message,
            CapturedOutput output) {
        assertThatThrownBy(() -> new SpringApplicationBuilder(TokensOnly.class)
                .web(WebApplicationType.NONE)
                // WHY: command line arguments outrank the tokens the test resources set.
                .run("--callers.public-token=" + text(publicToken), "--callers.staff-token=" + text(staffToken)))
                .hasStackTraceContaining(message);

        assertThat(output).contains(message).doesNotContain("secret-value", "other-value");
    }

    @Test
    void toStringMasksBothTokens() {
        assertThat(new CallerTokenProperties(SECRET, OTHER).toString()).doesNotContain(SECRET, OTHER);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
