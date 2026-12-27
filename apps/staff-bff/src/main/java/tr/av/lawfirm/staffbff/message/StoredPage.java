package tr.av.lawfirm.staffbff.message;

import java.util.List;

record StoredPage(List<StoredMessage> items, long total) {

    // WHY: copyOf refuses a missing list and a missing entry alike.
    StoredPage {
        items = List.copyOf(items);
    }

    MessagePage toPage() {
        long pages = (total + MessagePage.PAGE_SIZE - 1) / MessagePage.PAGE_SIZE;
        return new MessagePage(items.stream().map(StoredMessage::toRow).toList(), total, pages);
    }
}
