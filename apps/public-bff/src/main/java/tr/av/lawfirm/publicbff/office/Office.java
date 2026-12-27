package tr.av.lawfirm.publicbff.office;

import java.util.List;

public record Office(
        String name,
        String address,
        String phone,
        String embedUrl,
        String directionsUrl,
        List<String> openingHours,
        List<OpeningPeriod> openingPeriods,
        Double latitude,
        Double longitude) {

    public Office {
        openingHours = List.copyOf(openingHours);
        openingPeriods = List.copyOf(openingPeriods);
    }
}
