package tr.av.lawfirm.publicbff.common.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import tr.av.lawfirm.publicbff.common.Texts;

@Validated
@ConfigurationProperties(prefix = "bff.office")
public record OfficeProperties(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 300) String address,
        @Pattern(regexp = "^$|^\\+?[0-9 ()\\-]{7,20}$") String phone,
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]{10,300}$") String placeId,
        @Size(max = 300) String mapQuery,
        String openingHours,
        @DecimalMin(value = "-90", message = LATITUDE_RANGE) @DecimalMax(value = "90", message = LATITUDE_RANGE)
        Double latitude,
        @DecimalMin(value = "-180", message = LONGITUDE_RANGE) @DecimalMax(value = "180", message = LONGITUDE_RANGE)
        Double longitude) {

    private static final String LATITUDE_RANGE = "OFFICE_LATITUDE must be between -90 and 90";
    private static final String LONGITUDE_RANGE = "OFFICE_LONGITUDE must be between -180 and 180";

    public OfficeProperties {
        name = Texts.stripToNull(name);
        address = Texts.stripToNull(address);
        phone = Texts.stripToNull(phone);
        placeId = Texts.stripToNull(placeId);
        mapQuery = Texts.stripToNull(mapQuery);
        // WHY: parsed here only to stop startup on a bad entry.
        OpeningHoursEntry.parseAll(openingHours);
    }

    public List<OpeningHoursEntry> openingHoursEntries() {
        return OpeningHoursEntry.parseAll(openingHours);
    }

    @AssertTrue(message = "OFFICE_LATITUDE and OFFICE_LONGITUDE must be set together")
    public boolean isCoordinatesComplete() {
        return (latitude == null) == (longitude == null);
    }
}
