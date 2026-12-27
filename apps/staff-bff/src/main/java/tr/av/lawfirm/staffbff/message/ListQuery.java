package tr.av.lawfirm.staffbff.message;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// WHY: one object, so a bad parameter gets the same Turkish validation answer as a bad body.
public record ListQuery(
        @NotNull @Pattern(regexp = "NEW|ANSWERED") String status,
        @Min(1) @Max(100_000) Integer page) {

    public ListQuery {
        page = page == null ? 1 : page;
    }
}
