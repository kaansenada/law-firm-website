package tr.av.lawfirm.publicbff.common;

public final class Texts {

    private Texts() {
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public static String strip(String value) {
        return value == null ? null : value.strip();
    }

    public static String stripToNull(String value) {
        return hasText(value) ? value.strip() : null;
    }
}
