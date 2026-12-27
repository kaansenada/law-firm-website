package tr.av.lawfirm.contactservice;

// WHY: the values of src/test/resources/config/application.properties.
public final class TestCallers {

    public static final String PUBLIC_TOKEN = "test-only-public-token-0123456789abcdef";
    public static final String STAFF_TOKEN = "test-only-staff-token-0123456789abcdefg";
    public static final String PUBLIC_BFF = "Bearer " + PUBLIC_TOKEN;
    public static final String STAFF_BFF = "Bearer " + STAFF_TOKEN;

    private TestCallers() {
    }
}
