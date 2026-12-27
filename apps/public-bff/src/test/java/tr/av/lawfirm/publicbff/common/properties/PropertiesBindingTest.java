package tr.av.lawfirm.publicbff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

// WHY: OFFICE_NAME and OFFICE_ADDRESS have no default, so the test must supply them.
@SpringBootTest(classes = PropertiesBindingTest.PropertiesOnly.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"OFFICE_NAME=Örnek Hukuk Bürosu", "OFFICE_ADDRESS=Örnek Mah. No:1, İstanbul"})
class PropertiesBindingTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties({GooglePlacesProperties.class, MapsEmbedProperties.class,
            PrivacyProperties.class, ContactProperties.class, CorsProperties.class, OfficeProperties.class})
    static class PropertiesOnly {
    }

    @Autowired GooglePlacesProperties places;
    @Autowired MapsEmbedProperties embed;
    @Autowired PrivacyProperties privacy;
    @Autowired ContactProperties contact;
    @Autowired CorsProperties cors;
    @Autowired OfficeProperties office;

    @Test
    void applicationYmlDefaultsAreSafe() {
        assertThat(places.reviewsEnabled()).as("reviews stay off until the firm approves").isFalse();
        assertThat(places.reviewsSampleData()).as("made-up reviews are only for a local demo").isFalse();
        assertThat(places.apiKey()).isNullOrEmpty();
        assertThat(places.placeId()).isNullOrEmpty();
        assertThat(places.language()).isEqualTo("tr");
        assertThat(places.timeout()).isEqualTo(Duration.ofMillis(3000));
        assertThat(places.cacheTtl()).isEqualTo(Duration.ofMinutes(30));
        assertThat(embed.apiKey()).isNullOrEmpty();
        assertThat(privacy.currentNoticeVersion()).isEqualTo("2026-12");
        assertThat(contact.retentionDays()).isEqualTo(365);
        assertThat(contact.retention()).isEqualTo(Duration.ofDays(365));
        assertThat(contact.rateLimitSpec()).isEqualTo(new RateLimitSpec(5, Duration.ofMinutes(10)));
        assertThat(contact.notifyTo()).isNullOrEmpty();
        assertThat(contact.mailFrom()).isNullOrEmpty();
        assertThat(contact.notificationEnabled()).as("no mail in dev unless configured").isFalse();
        assertThat(cors.allowedOrigins()).containsExactly("http://localhost:4321");
        assertThat(office.name()).isEqualTo("Örnek Hukuk Bürosu");
        assertThat(office.phone()).as("blank optional values become null").isNull();
        assertThat(office.placeId()).isNull();
        assertThat(office.mapQuery()).isNull();
        assertThat(office.openingHoursEntries()).isEmpty();
        assertThat(office.latitude()).isNull();
        assertThat(office.longitude()).isNull();
    }

    @Test
    void placesToStringNeverPrintsTheKey() {
        GooglePlacesProperties withKey = new GooglePlacesProperties("AIza-not-a-real-key", "p", "tr",
                Duration.ofSeconds(3), true, false, Duration.ofMinutes(30));
        assertThat(withKey.toString()).doesNotContain("AIza-not-a-real-key").contains("apiKey=***");
    }

    @Test
    void rateLimitParsingIsLocaleIndependent() {
        assertThat(RateLimitSpec.parse("3/1H")).isEqualTo(new RateLimitSpec(3, Duration.ofHours(1)));
        assertThat(RateLimitSpec.parse(" 20 / 30s ")).isEqualTo(new RateLimitSpec(20, Duration.ofSeconds(30)));
        assertThatIllegalArgumentException().isThrownBy(() -> RateLimitSpec.parse("5 per minute"));
    }

    @Nested
    class Validation {

        private final ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(PropertiesOnly.class)
                .withPropertyValues(
                        "bff.google.places.language=tr",
                        "bff.google.places.timeout=3000",
                        "bff.google.places.cache-ttl=PT30M",
                        "bff.privacy.current-notice-version=2026-12",
                        "bff.contact.retention-days=365",
                        "bff.contact.rate-limit=5/10m",
                        "bff.contact.notification-retry-interval=PT5M",
                        "bff.cors.allowed-origins=http://localhost:4321",
                        "bff.office.name=Örnek Hukuk Bürosu",
                        "bff.office.address=Örnek Mah. No:1, İstanbul");

        @Test
        void aValidMinimalConfigurationStarts() {
            runner.run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(GooglePlacesProperties.class).reviewsEnabled())
                        .as("absent REVIEWS_ENABLED means false").isFalse();
            });
        }

        @Test
        void enablingReviewsRequiresKeyAndPlaceId() {
            runner.withPropertyValues("bff.google.places.reviews-enabled=true")
                    .run(context -> assertThat(context).getFailure()
                            .rootCause().hasMessageContaining("apiKey and placeId are required"));
        }

        @Test
        void enablingReviewsWithKeyAndPlaceIdStarts() {
            runner.withPropertyValues("bff.google.places.reviews-enabled=true",
                            "bff.google.places.api-key=dummy", "bff.google.places.place-id=ChIJexamplePlaceId_123")
                    .run(context -> assertThat(context).hasNotFailed());
            runner.withPropertyValues("bff.google.places.reviews-enabled=true",
                            "bff.google.places.api-key=  ", "bff.google.places.place-id=ChIJexamplePlaceId_123")
                    .run(context -> assertThat(context).as("a blank key counts as missing").hasFailed());
        }

        @Test
        void sampleReviewsStartWithoutKeyOrPlaceId() {
            runner.withPropertyValues("bff.google.places.reviews-sample-data=true")
                    .run(context -> assertThat(context).hasNotFailed());
        }

        @Test
        void sampleReviewsCannotBeCombinedWithRealReviews() {
            runner.withPropertyValues("bff.google.places.reviews-sample-data=true",
                            "bff.google.places.reviews-enabled=true",
                            "bff.google.places.api-key=dummy", "bff.google.places.place-id=ChIJexamplePlaceId_123")
                    .run(context -> assertThat(context).getFailure()
                            .rootCause().hasMessageContaining(
                                    "REVIEWS_SAMPLE_DATA and REVIEWS_ENABLED cannot both be true"));
        }

        @Test
        void notifyingRequiresMailFrom() {
            runner.withPropertyValues("bff.contact.notify-to=office@example.com")
                    .run(context -> assertThat(context).getFailure()
                            .rootCause().hasMessageContaining("mailFrom (MAIL_FROM) is required"));
            runner.withPropertyValues("bff.contact.notify-to=office@example.com",
                            "bff.contact.mail-from=website@example.com")
                    .run(context -> assertThat(context.getBean(ContactProperties.class).notificationEnabled()).isTrue());
        }

        @Test
        void officeNameAndAddressAreRequired() {
            runner.withPropertyValues("bff.office.name= ").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.office.address=").run(context -> assertThat(context).hasFailed());
        }

        @Test
        void aBadOpeningHoursEntryStopsStartupAndIsNamed() {
            runner.withPropertyValues("bff.office.opening-hours=Mo-Fr 09:00-18:00;Sa 13:00-10:00")
                    .run(context -> assertThat(context).getFailure().rootCause()
                            .hasMessageContaining("OFFICE_OPENING_HOURS").hasMessageContaining("'Sa 13:00-10:00'"));
        }

        @Test
        void officeCoordinatesMustBeSetTogether() {
            runner.withPropertyValues("bff.office.latitude=38.42")
                    .run(context -> assertThat(context).getFailure().rootCause()
                            .hasMessageContaining("OFFICE_LATITUDE and OFFICE_LONGITUDE must be set together"));
            runner.withPropertyValues("bff.office.latitude=", "bff.office.longitude=27.14")
                    .run(context -> assertThat(context).getFailure().rootCause()
                            .hasMessageContaining("OFFICE_LATITUDE and OFFICE_LONGITUDE must be set together"));
        }

        @Test
        void officeCoordinatesMustBeInRange() {
            runner.withPropertyValues("bff.office.latitude=90.1", "bff.office.longitude=27.14")
                    .run(context -> assertThat(context).getFailure().rootCause()
                            .hasMessageContaining("OFFICE_LATITUDE must be between -90 and 90"));
            runner.withPropertyValues("bff.office.latitude=38.42", "bff.office.longitude=-180.1")
                    .run(context -> assertThat(context).getFailure().rootCause()
                            .hasMessageContaining("OFFICE_LONGITUDE must be between -180 and 180"));
            runner.withPropertyValues("bff.office.latitude=NaN", "bff.office.longitude=27.14")
                    .run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.office.latitude=-90", "bff.office.longitude=180")
                    .run(context -> assertThat(context).hasNotFailed());
        }

        @Test
        void invalidValuesAreRejectedAtStartup() {
            runner.withPropertyValues("bff.office.phone=call us").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.office.place-id=bad id&x=1").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.google.places.place-id=../v1/other").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.contact.retention-days=0").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.contact.rate-limit=5 per minute").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.contact.notification-retry-interval=PT0S").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.contact.notify-to=not-an-email").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.contact.mail-from=not-an-email").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.privacy.current-notice-version=v1").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.google.places.timeout=10").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.google.places.cache-ttl=PT0S").run(context -> assertThat(context).hasFailed());
            runner.withPropertyValues("bff.cors.allowed-origins=*").run(context -> assertThat(context).hasFailed());
        }
    }
}
