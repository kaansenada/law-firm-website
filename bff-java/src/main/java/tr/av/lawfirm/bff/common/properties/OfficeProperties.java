package tr.av.lawfirm.bff.common.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.Delimiter;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.bff.common.Texts;

@Validated
@ConfigurationProperties(prefix = "bff.office")
public record OfficeProperties(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 300) String address,
        @Pattern(regexp = "^$|^\\+?[0-9 ()\\-]{7,20}$") String phone,
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]{10,300}$") String placeId,
        @Size(max = 300) String mapQuery,
        @NotNull @Delimiter(";") List<@NotBlank @Size(max = 100) String> openingHours) {

    public OfficeProperties {
        name = Texts.stripToNull(name);
        address = Texts.stripToNull(address);
        phone = Texts.stripToNull(phone);
        placeId = Texts.stripToNull(placeId);
        mapQuery = Texts.stripToNull(mapQuery);
        // WHY: a trailing ';' or an empty env value must not create blank lines.
        openingHours = openingHours == null ? List.of()
                : openingHours.stream().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }
}
