package tr.av.lawfirm.contactservice.contact;

import java.util.List;

public record ContactRequestPage(List<ContactRequestDetail> items, long total) {
}
