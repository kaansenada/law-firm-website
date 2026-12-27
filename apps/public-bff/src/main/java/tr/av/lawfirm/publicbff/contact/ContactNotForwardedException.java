package tr.av.lawfirm.publicbff.contact;

// WHY: carries nothing, so the shared handler answers with its generic 500 and there is nothing to leak.
public class ContactNotForwardedException extends RuntimeException {
}
