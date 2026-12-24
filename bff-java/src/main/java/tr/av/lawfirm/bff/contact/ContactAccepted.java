package tr.av.lawfirm.bff.contact;

public record ContactAccepted(String status) {

    public static final ContactAccepted RECEIVED = new ContactAccepted("RECEIVED");
}
