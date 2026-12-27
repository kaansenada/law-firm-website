package tr.av.lawfirm.staffbff.session;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record Credentials(
        @NotNull @Size(min = 1, max = 100) String username,
        @NotNull @Size(min = 1, max = 200) String password) {

    // WHY: neither the name nor the password may reach a log line, even by accident.
    @Override
    public String toString() {
        return "Credentials[username=***, password=***]";
    }
}
