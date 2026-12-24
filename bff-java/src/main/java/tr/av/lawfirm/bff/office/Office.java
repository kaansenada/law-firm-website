package tr.av.lawfirm.bff.office;

import java.util.List;

public record Office(
        String name,
        String address,
        String phone,
        String embedUrl,
        String directionsUrl,
        List<String> openingHours) {

    public Office {
        openingHours = List.copyOf(openingHours);
    }
}
