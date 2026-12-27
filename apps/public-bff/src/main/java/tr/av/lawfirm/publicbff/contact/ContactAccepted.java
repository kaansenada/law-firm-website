package tr.av.lawfirm.publicbff.contact;

public record ContactAccepted(String status) {

    public static final ContactAccepted RECEIVED = new ContactAccepted("RECEIVED");
}
