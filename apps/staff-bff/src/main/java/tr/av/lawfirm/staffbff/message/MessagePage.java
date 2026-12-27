package tr.av.lawfirm.staffbff.message;

import java.util.List;

public record MessagePage(List<MessageRow> items, long total, long pageCount) {

    // WHY: the contact service's page size, which its contract fixes.
    static final int PAGE_SIZE = 20;
}
