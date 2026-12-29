package tr.av.lawfirm.publicbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;

@ExtendWith(OutputCaptureExtension.class)
class StartupSettingsTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ContactServiceProperties.class)
    static class SettingsOnly {
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "secret-token-in-the-wrong-variable"})
    void aBadOrEmptyContactServiceUrlStopsTheStartAndIsNamedButNotPrinted(String url, CapturedOutput output) {
        assertThatThrownBy(() -> start("--bff.contact-service.url=" + url))
                .hasStackTraceContaining("CONTACT_SERVICE_URL must look like")
                .satisfies(failure -> assertThat(stackTrace(failure)).doesNotContainIgnoringCase("secret"));

        assertThat(output).contains("CONTACT_SERVICE_URL must look like").doesNotContainIgnoringCase("secret");
    }

    @Test
    void toStringHidesTheUrlAndTheToken() {
        assertThat(new ContactServiceProperties("http://secret", "secret-token").toString()).doesNotContain("secret");
    }

    // WHY: command line arguments outrank the values the test resources set.
    private static void start(String argument) {
        new SpringApplicationBuilder(SettingsOnly.class)
                .web(WebApplicationType.NONE)
                .properties("bff.contact-service.token=test-only-public-token-0123456789abcdef")
                .run(argument)
                .close();
    }

    private static String stackTrace(Throwable failure) {
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }
}
