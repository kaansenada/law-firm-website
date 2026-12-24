package tr.av.lawfirm.bff.office;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.bff.common.properties.MapsEmbedProperties;
import tr.av.lawfirm.bff.common.properties.OfficeProperties;

@Service
public class OfficeService {

    private static final Logger log = LoggerFactory.getLogger(OfficeService.class);

    static final String EMBED_BASE = "https://www.google.com/maps/embed/v1/place";
    static final String DIRECTIONS_BASE = "https://www.google.com/maps/dir/";
    static final String LANGUAGE = "tr";

    private final Office office;

    public OfficeService(OfficeProperties properties, MapsEmbedProperties embed) {
        String embedKey = embed.apiKey() == null || embed.apiKey().isBlank() ? null : embed.apiKey().strip();
        if (embedKey == null) {
            log.warn("office.embed_key_missing embedUrl has no key; the map will show an error until "
                    + "GOOGLE_MAPS_EMBED_API_KEY is set");
        }
        this.office = new Office(
                properties.name(),
                properties.address(),
                properties.phone(),
                embedUrl(properties, embedKey),
                directionsUrl(properties),
                properties.openingHours());
    }

    public Office office() {
        return office;
    }

    static String embedUrl(OfficeProperties properties, String embedKey) {
        String q = properties.placeId() != null
                ? "place_id:" + properties.placeId()
                : properties.mapQuery() != null ? properties.mapQuery() : properties.address();
        StringBuilder url = new StringBuilder(EMBED_BASE).append('?');
        if (embedKey != null) {
            url.append("key=").append(encode(embedKey)).append('&');
        }
        return url.append("q=").append(encode(q))
                .append("&language=").append(LANGUAGE)
                .toString();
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
