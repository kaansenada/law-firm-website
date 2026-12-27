package tr.av.lawfirm.publicbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.mail.autoconfigure.MailProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.web.server.autoconfigure.ForwardedHeaderStrategy;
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
    void forwardedHeadersAreResolvedByTheWebServer() {
        withApplicationYml(binder ->
                assertThat(binder.bind("server.request.header.forwarded.strategy", ForwardedHeaderStrategy.class).get())
                        .isEqualTo(ForwardedHeaderStrategy.WEB_SERVER));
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

    // WHY: these are optional, so a misspelled key would start the BFF normally and silently switch the feature off.
    @Test
    void optionalSettingsReachTheBff() {
        withApplicationYml(binder -> {
            assertThat(binder.bind("bff.contact.notify-to", String.class).get()).isEqualTo("office@example.com");
            assertThat(binder.bind("bff.contact.mail-from", String.class).get()).isEqualTo("website@example.com");
            assertThat(binder.bind("bff.google.places.reviews-enabled", Boolean.class).get()).isTrue();
            assertThat(binder.bind("bff.google.places.reviews-sample-data", Boolean.class).get()).isTrue();
            assertThat(binder.bind("bff.google.places.api-key", String.class).get()).isEqualTo("places-key");
            assertThat(binder.bind("bff.google.places.place-id", String.class).get()).isEqualTo("place-id");
            assertThat(binder.bind("bff.google.maps-embed.api-key", String.class).get()).isEqualTo("embed-key");
            assertThat(binder.bind("bff.office.place-id", String.class).get()).isEqualTo("place-id");
            assertThat(binder.bind("bff.office.phone", String.class).get()).isEqualTo("+90 232 000 00 00");
            assertThat(binder.bind("bff.office.map-query", String.class).get()).isEqualTo("map query");
            assertThat(binder.bind("bff.office.opening-hours", String.class).get()).isEqualTo("hours");
            assertThat(binder.bind("bff.office.latitude", Double.class).get()).isEqualTo(38.42);
            assertThat(binder.bind("bff.office.longitude", Double.class).get()).isEqualTo(27.14);
        }, "CONTACT_NOTIFY_TO=office@example.com", "MAIL_FROM=website@example.com", "REVIEWS_ENABLED=true",
                "REVIEWS_SAMPLE_DATA=true", "GOOGLE_PLACES_API_KEY=places-key", "GOOGLE_PLACE_ID=place-id", "GOOGLE_MAPS_EMBED_API_KEY=embed-key",
                "OFFICE_PHONE=+90 232 000 00 00", "OFFICE_MAP_QUERY=map query", "OFFICE_OPENING_HOURS=hours",
                "OFFICE_LATITUDE=38.42", "OFFICE_LONGITUDE=27.14");
    }

    private static void withApplicationYml(Consumer<Binder> assertions, String... environment) {
        new ApplicationContextRunner().withPropertyValues(environment)
                // WHY: a variable exported in the developer's shell must not change what these tests see.
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertions.accept(Binder.get(context.getEnvironment())));
    }
}
