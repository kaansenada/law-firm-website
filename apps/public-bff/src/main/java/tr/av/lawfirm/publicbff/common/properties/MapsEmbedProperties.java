package tr.av.lawfirm.publicbff.common.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "bff.google.maps-embed")
public record MapsEmbedProperties(String apiKey) {
}
