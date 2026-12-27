package tr.av.lawfirm.publicbff.office;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.publicbff.common.Texts;
import tr.av.lawfirm.publicbff.common.properties.MapsEmbedProperties;
import tr.av.lawfirm.publicbff.common.properties.OfficeProperties;
import tr.av.lawfirm.publicbff.common.properties.OpeningHoursEntry;

@Service
public class OfficeService {

    private static final Logger log = LoggerFactory.getLogger(OfficeService.class);

    static final String EMBED_BASE = "https://www.google.com/maps/embed/v1/place";
    // WHY: keyless output=embed is unofficial Google behaviour, kept only for local use without an embed key.
    static final String KEYLESS_EMBED_BASE = "https://www.google.com/maps";
    static final String DIRECTIONS_BASE = "https://www.google.com/maps/dir/";
    static final String LANGUAGE = "tr";
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    private final Office office;

    public OfficeService(OfficeProperties properties, MapsEmbedProperties embed) {
        String embedKey = Texts.stripToNull(embed.apiKey());
        if (embedKey == null) {
            log.warn("office.embed_key_missing using the keyless fallback map; "
                    + "set GOOGLE_MAPS_EMBED_API_KEY for production");
        }
        this.office = new Office(
                properties.name(),
                properties.address(),
                properties.phone(),
                embedUrl(properties, embedKey),
                directionsUrl(properties),
                properties.openingHoursEntries().stream().map(OfficeService::displayLine).toList(),
                openingPeriods(properties.openingHoursEntries()),
                properties.latitude(),
                properties.longitude());
    }

    public Office office() {
        return office;
    }

    private static String displayLine(OpeningHoursEntry entry) {
        List<DayOfWeek> days = entry.days();
        String dayText = dayName(days.getFirst()) + (days.size() > 1 ? "–" + dayName(days.getLast()) : "");
        return dayText + ": " + (entry.closed() ? "Kapalı" : entry.opens() + "–" + entry.closes());
    }

    private static String dayName(DayOfWeek day) {
        return day.getDisplayName(TextStyle.FULL_STANDALONE, TURKISH);
    }

    private static List<OpeningPeriod> openingPeriods(List<OpeningHoursEntry> entries) {
        return entries.stream()
                .filter(entry -> !entry.closed())
                .map(entry -> new OpeningPeriod(entry.days(), entry.opens().toString(), entry.closes().toString()))
                .toList();
    }

    static String embedUrl(OfficeProperties properties, String embedKey) {
        if (embedKey == null) {
            return keylessEmbedUrl(properties);
        }
        String q = properties.placeId() != null
                ? "place_id:" + properties.placeId()
                : properties.mapQuery() != null ? properties.mapQuery() : properties.address();
        return EMBED_BASE + "?key=" + encode(embedKey)
                + "&q=" + encode(q)
                + "&language=" + LANGUAGE;
    }

    // WHY: keyless cannot use place_id; the name makes Google pin the firm's listing, not a nearby building.
    static String keylessEmbedUrl(OfficeProperties properties) {
        String location = properties.mapQuery() != null ? properties.mapQuery() : properties.address();
        String q = properties.name() + ", " + location;
        return KEYLESS_EMBED_BASE + "?q=" + encode(q) + "&output=embed&hl=" + LANGUAGE;
    }

    static String directionsUrl(OfficeProperties properties) {
        StringBuilder url = new StringBuilder(DIRECTIONS_BASE)
                .append("?api=1&destination=").append(encode(properties.address()));
        if (properties.placeId() != null) {
            url.append("&destination_place_id=").append(encode(properties.placeId()));
        }
        return url.toString();
    }

    // WHY: query values need %20 for spaces, not '+'.
    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
