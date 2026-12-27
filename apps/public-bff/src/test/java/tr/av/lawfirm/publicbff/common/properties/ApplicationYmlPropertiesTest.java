package tr.av.lawfirm.publicbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.boot.context.properties.bind.Binder;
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

    // WHY: these are optional, so a misspelled key would start the BFF normally and silently switch the feature off.
    @Test
    void optionalSettingsReachTheBff() {
        withApplicationYml(binder -> {
            assertThat(binder.bind("bff.contact.rate-limit", String.class).get()).isEqualTo("1/1h");
            assertThat(binder.bind("bff.contact-service.url", String.class).get()).isEqualTo("http://contact-service:8082");
            assertThat(binder.bind("bff.contact-service.token", String.class).get()).isEqualTo("token");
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
        }, "CONTACT_RATE_LIMIT=1/1h", "CONTACT_SERVICE_URL=http://contact-service:8082",
                "CONTACT_SERVICE_PUBLIC_TOKEN=token", "REVIEWS_ENABLED=true",
                "REVIEWS_SAMPLE_DATA=true", "GOOGLE_PLACES_API_KEY=places-key", "GOOGLE_PLACE_ID=place-id", "GOOGLE_MAPS_EMBED_API_KEY=embed-key",
                "OFFICE_PHONE=+90 232 000 00 00", "OFFICE_MAP_QUERY=map query", "OFFICE_OPENING_HOURS=hours",
                "OFFICE_LATITUDE=38.42", "OFFICE_LONGITUDE=27.14");
    }

    private static void withApplicationYml(Consumer<Binder> assertions, String... environment) {
        new ApplicationContextRunner().withPropertyValues(environment)
                // WHY: the test resources set their own token, which would hide what application.yml reads.
                .withPropertyValues("spring.config.location=classpath:/application.yml")
                // WHY: a variable exported in the developer's shell must not change what these tests see.
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertions.accept(Binder.get(context.getEnvironment())));
    }
}
