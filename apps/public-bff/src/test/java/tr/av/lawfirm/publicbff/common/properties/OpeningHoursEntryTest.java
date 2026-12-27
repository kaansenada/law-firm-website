package tr.av.lawfirm.publicbff.common.properties;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static java.time.DayOfWeek.TUESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OpeningHoursEntryTest {

    @Test
    void rangesSingleDaysAndClosedDaysKeepTheConfiguredOrder() {
        assertThat(OpeningHoursEntry.parseAll(" Mo-Tu 09:00-18:00 ; Sa 10:00-13:00;Su closed; ")).containsExactly(
                new OpeningHoursEntry(List.of(MONDAY, TUESDAY), LocalTime.of(9, 0), LocalTime.of(18, 0)),
                new OpeningHoursEntry(List.of(SATURDAY), LocalTime.of(10, 0), LocalTime.of(13, 0)),
                new OpeningHoursEntry(List.of(SUNDAY), null, null));
    }

    @Test
    void anEmptyValueHasNoEntries() {
        assertThat(OpeningHoursEntry.parseAll(null)).isEmpty();
        assertThat(OpeningHoursEntry.parseAll(" ")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Xx 09:00-18:00", "Mo-Xx closed", "Fr-Mo 09:00-18:00", "Mo 18:00-09:00", "Mo 09:00-09:00",
            "Mo 9:00-18:00", "Mo 09:00-24:00", "Mo", "Pazartesi: 09:00–18:00"})
    void aBadEntryIsRejectedByName(String entry) {
        assertThatIllegalArgumentException().isThrownBy(() -> OpeningHoursEntry.parseAll("Su closed;" + entry))
                .withMessageContaining("OFFICE_OPENING_HOURS").withMessageContaining("'" + entry + "'");
    }

    @ParameterizedTest
    @CsvSource({"Mo-Fr 09:00-18:00, We closed", "Mo 09:00-12:00, Mo 13:00-18:00"})
    void theSameDayTwiceIsRejected(String first, String second) {
        assertThatIllegalArgumentException().isThrownBy(() -> OpeningHoursEntry.parseAll(first + ";" + second))
                .withMessageContaining("OFFICE_OPENING_HOURS").withMessageContaining("'" + second + "'")
                .withMessageContaining("twice");
    }
}
