package tr.av.lawfirm.staffbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

@ExtendWith(OutputCaptureExtension.class)
class StartupSettingsTest {

    private static final String SALT_AND_HASH = "SECRETsecretSECRETsecretSECRETsecretSECRETsecretSECRE";

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties({StaffAccountProperties.class, ContactServiceProperties.class,
            StaffLoginProperties.class})
    static class SettingsOnly {
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "-", value = {
            "account.username | - | STAFF_USERNAME must be set",
            "account.username | '   ' | STAFF_USERNAME must be set",
            "account.username | secret-name-secret-name-secret-name-secret-name-secret-name-secret-name-secret-name-secret-name-secret-name | STAFF_USERNAME must be set",
            "account.password-hash | - | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "account.password-hash | secret-plain-password | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "account.password-hash | $2b$09$" + SALT_AND_HASH + " | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "account.password-hash | $2x$10$" + SALT_AND_HASH + " | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "account.password-hash | $2b$10$SECRETtooShort | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "account.password-hash | \"$2b$10$" + SALT_AND_HASH + "\" | STAFF_PASSWORD_HASH must be a bcrypt hash",
            "login.rate-limit | - | STAFF_LOGIN_RATE_LIMIT must look like 5/10m",
            "login.rate-limit | secret-five-per-minute | STAFF_LOGIN_RATE_LIMIT must look like 5/10m",
            "contact-service.url | - | CONTACT_SERVICE_URL must look like",
            "contact-service.url | secret-token-in-the-wrong-variable | CONTACT_SERVICE_URL must look like",
            "contact-service.token | - | CONTACT_SERVICE_STAFF_TOKEN needs",
            "contact-service.token | secret-too-short | CONTACT_SERVICE_STAFF_TOKEN needs"})
    void aBadOrEmptySettingStopsTheStartAndIsNamedButNotPrinted(String property, String value, String message,
            CapturedOutput output) {
        String sent = value == null ? "" : value;

        assertThatThrownBy(() -> start("--staff." + property + "=" + sent))
                .hasStackTraceContaining(message)
                .satisfies(failure -> assertThat(stackTrace(failure)).doesNotContainIgnoringCase("secret"));

        assertThat(output).contains(message).doesNotContainIgnoringCase("secret");
    }

    @ParameterizedTest
    @ValueSource(strings = {"$2a$10$", "$2b$12$", "$2y$31$"})
    void theAcceptedBcryptForms(String prefix) {
        try (ConfigurableApplicationContext context =
                start("--staff.account.password-hash=" + prefix + SALT_AND_HASH)) {
            assertThat(context.getBean(StaffAccountProperties.class).passwordHash()).startsWith(prefix);
        }
    }

    @Test
    void toStringHidesTheAccountAndTheToken() {
        assertThat(new StaffAccountProperties("secret-name", "secret-hash").toString()).doesNotContain("secret");
        assertThat(new ContactServiceProperties("http://secret", "secret-token").toString()).doesNotContain("secret");
    }

    // WHY: command line arguments outrank the values the test resources set.
    private static ConfigurableApplicationContext start(String argument) {
        return new SpringApplicationBuilder(SettingsOnly.class)
                .web(WebApplicationType.NONE)
                .properties("staff.contact-service.url=http://localhost:8082")
                .run(argument);
    }

    private static String stackTrace(Throwable failure) {
        java.io.StringWriter text = new java.io.StringWriter();
        failure.printStackTrace(new java.io.PrintWriter(text));
        return text.toString();
    }
}
