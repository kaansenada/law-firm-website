package tr.av.lawfirm.publicbff.reviews;

// WHY: no cause is attached: a RestClientResponseException message contains Google's response body.
class PlacesFetchException extends RuntimeException {

    enum Reason { TIMEOUT, HTTP_ERROR, IO_ERROR, INVALID_RESPONSE }

    private final Reason reason;
    private final Integer httpStatus;

    PlacesFetchException(Reason reason, Integer httpStatus) {
        super("places fetch failed: " + reason + (httpStatus == null ? "" : " status=" + httpStatus), null, false, false);
        this.reason = reason;
        this.httpStatus = httpStatus;
    }

    Reason reason() {
        return reason;
    }

    Integer httpStatus() {
        return httpStatus;
    }
}
