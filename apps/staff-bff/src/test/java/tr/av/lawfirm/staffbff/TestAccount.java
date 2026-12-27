package tr.av.lawfirm.staffbff;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;

// WHY: made up, and hashed at run time, so no hash of a password that works is in the repository.
final class TestAccount {

    static final String USERNAME = "ornek-kullanici";
    // WHY: exactly 72 bytes, the most bcrypt reads, so one more character shows whether the rest is ignored.
    static final String PASSWORD = "test-only-password-" + "x".repeat(53);

    private TestAccount() {
    }

    static void register(DynamicPropertyRegistry registry) {
        String hash = new BCryptPasswordEncoder(10).encode(PASSWORD);
        registry.add("staff.account.password-hash", () -> hash);
    }
}
