package tr.av.lawfirm.staffbff.session;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tr.av.lawfirm.staffbff.common.properties.StaffAccountProperties;

@Component
class StaffAccount {

    // WHY: bcrypt reads no further, so a longer password would match by its first 72 bytes.
    private static final int BCRYPT_MAX_BYTES = 72;

    private final StaffAccountProperties account;
    private final PasswordEncoder encoder;

    StaffAccount(StaffAccountProperties account, PasswordEncoder encoder) {
        this.account = account;
        this.encoder = encoder;
    }

    boolean accepts(Credentials credentials) {
        boolean fits = credentials.password().getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
        // WHY: the hash is checked whatever the name is, so the time taken does not tell whether the name was right.
        boolean passwordMatches = encoder.matches(fits ? credentials.password() : "too long", account.passwordHash());
        return fits && passwordMatches && account.username().equals(credentials.username());
    }
}
