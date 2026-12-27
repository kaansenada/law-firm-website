package tr.av.lawfirm.contactservice.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.mail.autoconfigure.MailProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

// WHY: Spring ignores a misspelled key in silence, so these check settings whose loss would be easy to overlook.
class ApplicationYmlPropertiesTest {

    @Test
    void errorResponseSettingsAreBoundFromTheCurrentPrefix() {
        withApplicationYml(binder -> {
            ErrorProperties error = binder.bind("spring.web.error", ErrorProperties.class).get();
            assertThat(error.getIncludeStacktrace()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
            assertThat(error.getIncludeMessage()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
            assertThat(error.isIncludeException()).isFalse();
            assertThat(error.getIncludeBindingErrors()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
        });
    }

    @Test
    void mailIsEncryptedByDefaultAndNeverWaitsForeverForTheServer() {
        withApplicationYml(binder ->
                assertThat(binder.bind("spring.mail", MailProperties.class).get().getProperties())
                        .containsEntry("mail.smtp.starttls.enable", "true")
                        .containsEntry("mail.smtp.starttls.required", "true")
                        .containsEntry("mail.smtp.connectiontimeout", "5000")
                        .containsEntry("mail.smtp.timeout", "5000")
                        .containsEntry("mail.smtp.writetimeout", "5000"));
    }

    @Test
    void mailServerAndLoginAreReadFromApplicationYml() {
        withApplicationYml(binder -> {
            MailProperties mail = binder.bind("spring.mail", MailProperties.class).get();
            assertThat(mail.getPort()).isEqualTo(1025);
            assertThat(mail.getUsername()).as("empty when the key is read, null when it is misspelled").isEmpty();
            assertThat(mail.getPassword()).as("empty when the key is read, null when it is misspelled").isEmpty();
        });
    }

    // WHY: these are optional or have defaults, so a misspelled key would silently ignore what the operator set.
    @Test
    void environmentVariablesReachTheService() {
        withApplicationYml(binder -> {
            assertThat(binder.bind("contact.notify-to", String.class).get()).isEqualTo("office@example.com");
            assertThat(binder.bind("contact.mail-from", String.class).get()).isEqualTo("website@example.com");
            assertThat(binder.bind("contact.retention-days", Integer.class).get()).isEqualTo(30);
            assertThat(binder.bind("contact.notification-retry-interval", String.class).get()).isEqualTo("PT1M");
            assertThat(binder.bind("privacy.current-notice-version", String.class).get()).isEqualTo("2027-01");
            assertThat(binder.bind("callers.public-token", String.class).get()).isEqualTo("public");
            assertThat(binder.bind("callers.staff-token", String.class).get()).isEqualTo("staff");
        }, "CONTACT_NOTIFY_TO=office@example.com", "MAIL_FROM=website@example.com", "CONTACT_RETENTION_DAYS=30",
                "CONTACT_NOTIFICATION_RETRY_INTERVAL=PT1M", "PRIVACY_NOTICE_CURRENT_VERSION=2027-01",
                "CONTACT_SERVICE_PUBLIC_TOKEN=public", "CONTACT_SERVICE_STAFF_TOKEN=staff");
    }

    private static void withApplicationYml(Consumer<Binder> assertions, String... environment) {
        new ApplicationContextRunner().withPropertyValues(environment)
                // WHY: the test resources set their own tokens, which would hide what application.yml reads.
                .withPropertyValues("spring.config.location=classpath:/application.yml")
                // WHY: a variable exported in the developer's shell must not change what these tests see.
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertions.accept(Binder.get(context.getEnvironment())));
    }
}
