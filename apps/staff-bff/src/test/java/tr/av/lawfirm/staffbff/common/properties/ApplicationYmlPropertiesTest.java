package tr.av.lawfirm.staffbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

// WHY: Spring ignores a misspelled key in silence, so these check that each variable arrives where it is read.
class ApplicationYmlPropertiesTest {

    @Test
    void theVariablesReachTheirSettings() {
        withApplicationYml(binder -> {
            assertThat(binder.bind("staff.account.username", String.class).get()).isEqualTo("name");
            assertThat(binder.bind("staff.account.password-hash", String.class).get()).isEqualTo("$2b$10$hash");
            assertThat(binder.bind("staff.contact-service.url", String.class).get()).isEqualTo("http://service:8082");
            assertThat(binder.bind("staff.contact-service.token", String.class).get()).isEqualTo("token");
            assertThat(binder.bind("staff.login.rate-limit", String.class).get()).isEqualTo("1/1h");
            assertThat(binder.bind("server.tomcat.remoteip.internal-proxies", String.class).get()).isEqualTo("10.0.0.1/32");
        }, "STAFF_USERNAME=name", "STAFF_PASSWORD_HASH=$2b$10$hash", "CONTACT_SERVICE_URL=http://service:8082",
                "CONTACT_SERVICE_STAFF_TOKEN=token", "TRUSTED_PROXIES=10.0.0.1/32", "STAFF_LOGIN_RATE_LIMIT=1/1h");
    }

    @Test
    void theAccountAndTheTokenHaveNoDefault() {
        withApplicationYml(binder -> {
            for (String setting : new String[] {"staff.account.username", "staff.account.password-hash",
                    "staff.contact-service.token"}) {
                assertThat(binder.bind(setting, String.class).orElse("")).as(setting).isEmpty();
            }
        });
    }

    private static void withApplicationYml(Consumer<Binder> assertions, String... environment) {
        new ApplicationContextRunner().withPropertyValues(environment)
                // WHY: the test resources set their own values, which would hide what application.yml reads.
                .withPropertyValues("spring.config.location=classpath:/application.yml")
                // WHY: a variable exported in the developer's shell must not change what these tests see.
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertions.accept(Binder.get(context.getEnvironment())));
    }
}
