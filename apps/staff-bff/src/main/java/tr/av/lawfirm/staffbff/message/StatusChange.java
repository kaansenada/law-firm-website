package tr.av.lawfirm.staffbff.message;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// WHY: a String, not the enum, because Jackson would also accept the enum's position as a number.
public record StatusChange(@NotNull @Pattern(regexp = "NEW|ANSWERED") String status) {
}
