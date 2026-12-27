package tr.av.lawfirm.staffbff.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MessageRowTest {

    @Test
    void thePreviewIsOneLine() {
        assertThat(MessageRow.previewOf("  Merhaba,\r\n\r\nrandevu\t almak\u2028\u00a0istiyorum.  "))
                .isEqualTo("Merhaba, randevu almak istiyorum.");
    }

    @Test
    void aMessageOfExactly100CodePointsStaysAsItIs() {
        String words = "kelime ".repeat(14) + "ab";

        assertThat(MessageRow.previewOf(words)).isEqualTo(words).hasSize(100);
        assertThat(MessageRow.previewOf("\uD83D\uDE00".repeat(100))).isEqualTo("\uD83D\uDE00".repeat(100));
    }

    @Test
    void aLongerMessageEndsAtAWholeWordWithAnEllipsis() {
        assertThat(MessageRow.previewOf("kelime ".repeat(14) + "abc")).isEqualTo("kelime ".repeat(14).strip() + "…");
        assertThat(MessageRow.previewOf("a".repeat(99) + " b")).isEqualTo("a".repeat(99) + "…");
        assertThat(MessageRow.previewOf("Merhaba, " + "a".repeat(100))).isEqualTo("Merhaba…");
        assertThat(MessageRow.previewOf("Merhaba - " + "a".repeat(100))).isEqualTo("Merhaba…");
    }

    @Test
    void aWordTooLongToKeepIsCutBetweenCharacters() {
        assertThat(MessageRow.previewOf("a".repeat(101))).isEqualTo("a".repeat(99) + "…");
        assertThat(MessageRow.previewOf("\uD83D\uDE00".repeat(101))).isEqualTo("\uD83D\uDE00".repeat(99) + "…");
    }

    // WHY: a family emoji, a flag, a skin tone and a letter with a separate accent, each several code points long.
    @ParameterizedTest
    @ValueSource(strings = {"\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67",
            "\uD83C\uDDF9\uD83C\uDDF7", "\uD83D\uDC4D\uD83C\uDFFD", "e\u0301"})
    void aCharacterThatWouldCrossTheLimitIsLeftOutWhole(String character) {
        String start = "a".repeat(100 - character.codePointCount(0, character.length()));

        assertThat(MessageRow.previewOf(start + character + "tail")).isEqualTo(start + "…");
        assertThat(MessageRow.previewOf(start.substring(1) + character + "tail"))
                .isEqualTo(start.substring(1) + character + "…");
    }

    @Test
    void noRecordPrintsPersonalData() {
        StoredMessage stored = new StoredMessage("1", "secret-name", "secret@example.com", "secret-phone",
                "secret-text", Instant.EPOCH, MessageStatus.NEW);
        StoredPage page = new StoredPage(List.of(stored), 1);

        assertThat(List.of(stored, page, stored.toMessage(), stored.toRow(), page.toPage()).toString())
                .doesNotContain("secret");
    }
}
