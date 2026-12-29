package tr.av.lawfirm.websupport;

// WHY: the two contact contracts repeat these as `pattern`, so they keep to syntax that Java and ECMA read alike.
public final class ContactPatterns {

    // WHY: the name is a line of the email to the office; format characters stay, some scripts need the joiners.
    public static final String NAME = "^[^\\u0000-\\u001F\\u007F-\\u009F\\u2028\\u2029]*$";

    // WHY: only the first dot after the domain's first character can match, so a run of dots is not retried dot by dot.
    public static final String EMAIL = "^[^\\s@]+@[^\\s@][^\\s@.]*\\.[^\\s@]+$";

    // WHY: an empty address is left to the required check, or it would get two errors.
    public static final String EMAIL_OR_EMPTY = "|" + EMAIL;

    private ContactPatterns() {
    }
}
