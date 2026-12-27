package tr.av.lawfirm.contactservice.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

@SpringBootTest(classes = PropertiesBindingTest.PropertiesOnly.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PropertiesBindingTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties({PrivacyProperties.class, ContactProperties.class})
    static class PropertiesOnly {
    }

    @Autowired PrivacyProperties privacy;
    @Autowired ContactProperties contact;

    @Test
    void applicationYmlDefaultsAreSafe() {
        assertThat(privacy.currentNoticeVersion()).isEqualTo("2026-12");
        assertThat(contact.retentionDays()).isEqualTo(365);
        assertThat(contact.retention()).isEqualTo(Duration.ofDays(365));
        assertThat(contact.notifyTo()).isNullOrEmpty();
        assertThat(contact.mailFrom()).isNullOrEmpty();
        assertThat(contact.notificationEnabled()).as("no mail in dev unless configured").isFalse();
    }

    @Nested
    class Validation {

        private final ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(PropertiesOnly.class)
                .withPropertyValues(
                        "privacy.current-notice-version=2026-12",
                        "contact.retention-days=365",
                        "contact.notification-retry-interval=PT5M");

        @Test
        void aValidMinimalConfigurationStarts() {
            runner.run(context -> assertThat(context).hasNotFailed());
        }

        @Test
        void notifyingRequiresMailFrom() {
            runner.withPropertyValues("contact.notify-to=office@example.com")
                    .run(context -> assertThat(context).getFailure()
                            .rootCause().hasMessageContaining("mailFrom (MAIL_FROM) is required"));
            runner.withPropertyValues("contact.notify-to=office@example.com", "contact.mail-from=website@example.com")
                    .run(context -> assertThat(context.getBean(ContactProperties.class).notificationEnabled()).isTrue());
        }

        @Test
        void invalidValuesAreRejectedAtStartup() {
            runner.withPropertyValues("contact.retention-days=0").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("contact.notification-retry-interval=PT0S").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("contact.notify-to=not-an-email").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("contact.mail-from=not-an-email").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("privacy.current-notice-version=v1").run(context -> assertThat(context).hasFailed());
        }
    }
}
