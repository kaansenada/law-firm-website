package tr.av.lawfirm.publicbff.office;

import java.time.DayOfWeek;
import java.util.List;

public record OpeningPeriod(List<DayOfWeek> days, String opens, String closes) {

    public OpeningPeriod {
        days = List.copyOf(days);
    }
}
