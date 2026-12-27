package tr.av.lawfirm.staffbff.message;

import java.text.BreakIterator;
import java.time.Instant;
import java.util.Locale;

public record MessageRow(String id, String fullName, Instant createdAt, String preview) {

    static final int PREVIEW_CODE_POINTS = 100;

    // WHY: cut between characters as a reader sees them, so an emoji made of several code points stays whole.
    static String previewOf(String message) {
        String line = message.replaceAll("(?U)\\s+", " ").strip();
        BreakIterator characters = BreakIterator.getCharacterInstance(Locale.ROOT);
        characters.setText(line);
        int end = 0;
        int next = characters.next();
        while (next != BreakIterator.DONE && line.codePointCount(0, next) <= PREVIEW_CODE_POINTS) {
            end = next;
            next = characters.next();
        }
        return line.substring(0, end).stripTrailing();
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "MessageRow[id=" + id + "]";
    }
}
