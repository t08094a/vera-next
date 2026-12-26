package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.LetterReference.MediaType;
import de.vera.next.mandate.internal.MandateLetters.LetterFile;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Values that carry the bytes of a letter (030 FR-012, FR-015). */
class LetterValuesTest {

  /** The reference of the letters. */
  private static final LetterReference REFERENCE =
      new LetterReference(
          "AAAAAAAAAAAAAAAAAAAAAA", MediaType.PDF, 3, Instant.parse("2026-11-29T10:00:00Z"), false);

  /**
   * Bytes of a letter.
   *
   * @param last the last byte
   * @return new bytes
   */
  private static byte[] bytes(int last) {
    return new byte[] {1, 2, (byte) last};
  }

  /** Two letters are equal if their bytes are, not only if they share the same array. */
  @Test
  @DisplayName("Schreiben werden nach ihrem Inhalt verglichen")
  void equality() {
    CheckedLetter checked = new CheckedLetter(REFERENCE, bytes(3));
    LetterFile file = new LetterFile("Kuendigung.pdf", MediaType.PDF, bytes(3));

    assertThat(checked)
        .isEqualTo(new CheckedLetter(REFERENCE, bytes(3)))
        .hasSameHashCodeAs(new CheckedLetter(REFERENCE, bytes(3)))
        .isNotEqualTo(new CheckedLetter(REFERENCE, bytes(4)))
        .isNotEqualTo(new CheckedLetter(REFERENCE.asAddedToArchived(), bytes(3)));
    assertThat(file)
        .isEqualTo(new LetterFile("Kuendigung.pdf", MediaType.PDF, bytes(3)))
        .hasSameHashCodeAs(new LetterFile("Kuendigung.pdf", MediaType.PDF, bytes(3)))
        .isNotEqualTo(new LetterFile("Kuendigung.pdf", MediaType.PDF, bytes(4)))
        .isNotEqualTo(new LetterFile("Ruecknahme.pdf", MediaType.PDF, bytes(3)))
        .isNotEqualTo(new LetterFile("Kuendigung.pdf", MediaType.JPEG, bytes(3)));
  }

  /** Logs never show the content or the name, which contains the number of the mandate. */
  @Test
  @DisplayName("die Textform nennt weder Inhalt noch Dateinamen")
  void text() {
    assertThat(new LetterFile("Kuendigung-10042.pdf", MediaType.PDF, bytes(3)))
        .hasToString("LetterFile[mediaType=PDF]");
    assertThat(new CheckedLetter(REFERENCE, bytes(3)))
        .hasToString("CheckedLetter[" + REFERENCE + "]");
  }
}
