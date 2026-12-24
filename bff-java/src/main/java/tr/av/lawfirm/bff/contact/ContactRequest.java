package tr.av.lawfirm.bff.contact;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactRequest(
        @NotBlank @Size(min = 2, max = 100) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = "^\\+?[0-9 ()\\-]{7,20}$") String phone,
        @NotBlank @Size(min = 10, max = 2000) String message,
        @NotNull @AssertTrue Boolean privacyNoticeRead,
        @NotBlank @Pattern(regexp = "^\\d{4}-\\d{2}$") String privacyNoticeVersion,
        @Size(max = 200) String website) {

    // WHY: validation must see the value that is stored, so padding cannot satisfy the minimum length.
    public ContactRequest {
        fullName = strip(fullName);
        email = strip(email);
        // WHY: the contract pattern accepts an all-space phone, so blank must mean "no phone", not a 400.
        phone = phone == null || phone.isBlank() ? null : phone.strip();
        message = strip(message);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    public boolean honeypotFilled() {
        return website != null && !website.isBlank();
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "ContactRequest[fullName=***, email=***, phone=" + (phone == null ? "null" : "***")
                + ", message=***, privacyNoticeRead=" + privacyNoticeRead
                + ", privacyNoticeVersion=" + privacyNoticeVersion
                + ", honeypotFilled=" + honeypotFilled() + "]";
    }
}
