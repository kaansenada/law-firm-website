package tr.av.lawfirm.websupport;

import java.util.regex.Pattern;

public final class ServiceTokens {

    // WHY: printable ASCII without spaces, so the token survives an HTTP header and an env file unchanged.
    private static final Pattern STRONG = Pattern.compile("[\\x21-\\x7E]{32,}");

    private ServiceTokens() {
    }

    public static boolean isStrong(String token) {
        return token != null && STRONG.matcher(token).matches();
    }
}
