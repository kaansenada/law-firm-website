package tr.av.lawfirm.staffbff.message;

import java.text.BreakIterator;
import java.time.Instant;
import java.util.Locale;

public record MessageRow(String id, String fullName, Instant createdAt, String preview) {

    static final int PREVIEW_CODE_POINTS = 100;
    private static final String ELLIPSIS = "…";

    static String previewOf(String message) {
        String line = message.replaceAll("(?U)\\s+", " ").strip();
        if (line.codePointCount(0, line.length()) <= PREVIEW_CODE_POINTS) {
            return line;
        }
        String start = line.substring(0, wholeCharactersWithin(line, PREVIEW_CODE_POINTS - ELLIPSIS.length()));
        if (line.charAt(start.length()) != ' ' && start.lastIndexOf(' ') > 0) {
            start = start.substring(0, start.lastIndexOf(' '));
        }
        return start.replaceAll("[\\s,;:\\p{Pd}]+$", "") + ELLIPSIS;
    }

    // WHY: cut between characters as a reader sees them, so an emoji made of several code points stays whole.
    private static int wholeCharactersWithin(String line, int codePoints) {
        BreakIterator characters = BreakIterator.getCharacterInstance(Locale.ROOT);
        characters.setText(line);
        int end = 0;
        int next = characters.next();
        while (next != BreakIterator.DONE && line.codePointCount(0, next) <= codePoints) {
            end = next;
            next = characters.next();
        }
        return end;
    }

    // WHY: personal data must never reach a log line, even by accident.
    @Override
    public String toString() {
        return "MessageRow[id=" + id + "]";
    }
}
