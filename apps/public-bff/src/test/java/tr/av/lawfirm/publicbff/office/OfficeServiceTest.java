package tr.av.lawfirm.publicbff.office;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tr.av.lawfirm.publicbff.common.properties.MapsEmbedProperties;
import tr.av.lawfirm.publicbff.common.properties.OfficeProperties;

@ExtendWith(OutputCaptureExtension.class)
class OfficeServiceTest {

    static final String EMBED_KEY = "embed-key-not-real";
    static final String PLACE_ID = "ChIJexamplePlaceId_123";
    static final String ADDRESS = "Örnek Mah. Örnek Cad. No:1 & 2, 34000 Beşiktaş/İstanbul";

    static OfficeProperties properties(String phone, String placeId, String mapQuery) {
        return new OfficeProperties("Örnek Hukuk Bürosu", ADDRESS, phone, placeId, mapQuery,
                "Mo-Fr 09:00-18:00;Sa-Su closed", 38.42, 27.14);
    }

    @Test
    void happyPathWithPlaceIdAndEmbedKey() {
        Office office = new OfficeService(properties("+90 212 000 00 00", PLACE_ID, null),
                new MapsEmbedProperties(EMBED_KEY)).office();

        assertThat(office.name()).isEqualTo("Örnek Hukuk Bürosu");
        assertThat(office.address()).isEqualTo(ADDRESS);
        assertThat(office.phone()).isEqualTo("+90 212 000 00 00");
        assertThat(office.openingHours()).containsExactly("Pazartesi–Cuma: 09:00–18:00", "Cumartesi–Pazar: Kapalı");
        assertThat(office.openingPeriods()).as("closed days are left out").containsExactly(new OpeningPeriod(
                List.of(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY), "09:00", "18:00"));
        assertThat(office.latitude()).isEqualTo(38.42);
        assertThat(office.longitude()).isEqualTo(27.14);
        assertThat(office.embedUrl()).isEqualTo("https://www.google.com/maps/embed/v1/place?key=" + EMBED_KEY
                + "&q=place_id%3A" + PLACE_ID + "&language=tr");
        assertThat(office.directionsUrl()).isEqualTo("https://www.google.com/maps/dir/?api=1&destination="
                + "%C3%96rnek%20Mah.%20%C3%96rnek%20Cad.%20No%3A1%20%26%202%2C%2034000%20Be%C5%9Fikta%C5%9F%2F%C4%B0stanbul"
                + "&destination_place_id=" + PLACE_ID);
    }

    @Test
    void withoutPlaceIdTheMapUsesTheMapQueryAndDirectionsHaveNoPlaceId() {
        Office office = new OfficeService(properties(null, null, "Örnek Hukuk Bürosu Beşiktaş"),
                new MapsEmbedProperties(EMBED_KEY)).office();

        assertThat(office.embedUrl()).contains("&q=%C3%96rnek%20Hukuk%20B%C3%BCrosu%20Be%C5%9Fikta%C5%9F&");
        assertThat(office.directionsUrl()).doesNotContain("destination_place_id");
    }

    @Test
    void withoutPlaceIdOrMapQueryTheMapUsesTheAddress() {
        Office office = new OfficeService(properties(null, null, null), new MapsEmbedProperties(EMBED_KEY)).office();

        assertThat(office.embedUrl()).contains("&q=" + OfficeService.encode(ADDRESS) + "&");
    }

    static final String ENCODED_NAME_PREFIX = "%C3%96rnek%20Hukuk%20B%C3%BCrosu%2C%20";

    static final String KEYLESS_ADDRESS_URL = "https://www.google.com/maps?q=" + ENCODED_NAME_PREFIX
            + "%C3%96rnek%20Mah.%20%C3%96rnek%20Cad.%20No%3A1%20%26%202%2C%2034000%20Be%C5%9Fikta%C5%9F%2F%C4%B0stanbul"
            + "&output=embed&hl=tr";

    static final String KEYLESS_MAP_QUERY_URL = "https://www.google.com/maps?q=" + ENCODED_NAME_PREFIX
            + "%C3%96rnek%20Cad.%20No%3A1%2C%20Be%C5%9Fikta%C5%9F"
            + "&output=embed&hl=tr";

    @Test
    void withoutEmbedKeyOrMapQueryTheKeylessMapSearchesByNameAndAddress(CapturedOutput output) {
        Office office = new OfficeService(properties(null, null, null), new MapsEmbedProperties(null)).office();

        assertThat(office.embedUrl()).isEqualTo(KEYLESS_ADDRESS_URL);
        assertThat(output.getAll())
                .contains("office.embed_key_missing using the keyless fallback map")
                .doesNotContain("Örnek");
    }

    @Test
    void aBlankEmbedKeyBehavesAsMissing() {
        Office office = new OfficeService(properties(null, null, null), new MapsEmbedProperties(" ")).office();

        assertThat(office.embedUrl()).isEqualTo(KEYLESS_ADDRESS_URL).doesNotContain("key=");
    }

    @Test
    void withoutEmbedKeyTheKeylessMapSearchesByNameAndMapQueryAndIgnoresThePlaceId() {
        Office office = new OfficeService(properties(null, PLACE_ID, "Örnek Cad. No:1, Beşiktaş"),
                new MapsEmbedProperties(null)).office();

        assertThat(office.embedUrl()).isEqualTo(KEYLESS_MAP_QUERY_URL).doesNotContain("place_id");
        assertThat(office.directionsUrl()).contains("&destination_place_id=" + PLACE_ID);
    }

    @Test
    void theEmbedKeyIsEncodedAndAppearsOnlyInTheEmbedUrl() {
        Office office = new OfficeService(properties(null, PLACE_ID, null),
                new MapsEmbedProperties("a&b=c d")).office();

        assertThat(office.embedUrl()).startsWith(OfficeService.EMBED_BASE + "?key=a%26b%3Dc%20d&q=");
        assertThat(office.directionsUrl()).doesNotContain("key");
    }
}
