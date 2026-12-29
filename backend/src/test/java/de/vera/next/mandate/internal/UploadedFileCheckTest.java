package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The check shared by letters and signed documents (044 tasks.md T005; spec FR-004, FR-005). */
class UploadedFileCheckTest {

  private final UploadedFileCheck check = new UploadedFileCheck(new UploadSlots());

  /**
   * The error of a rejected file.
   *
   * @param upload the bytes
   * @return the error
   */
  private FieldError error(byte[] upload) {
    return catchThrowableOfType(ValidationFailedException.class, () -> check.check(upload, "file"))
        .errors()
        .getFirst();
  }

  /** A PDF stays unchanged, an image is rewritten as JPEG. */
  @Test
  @DisplayName("PDF unverändert, Bild als JPEG neu geschrieben")
  void accepted() throws Exception {
    byte[] pdf = LetterTestFiles.pdf(20, "x");
    ScannedFile document = check.check(pdf, "file");
    assertThat(document.content()).isEqualTo(pdf);
    assertThat(document.mediaType()).isEqualTo(LetterReference.MediaType.PDF);

    byte[] png = LetterTestFiles.image("png");
    ScannedFile image = check.check(png, "file");
    assertThat(image.mediaType()).isEqualTo(LetterReference.MediaType.JPEG);
    assertThat(image.content()).isNotEqualTo(png).startsWith(0xFF, 0xD8);
  }

  /** The reason stands at the named field. */
  @Test
  @DisplayName("abgewiesene Dateien mit Grund am genannten Feld")
  void rejected() throws Exception {
    assertThat(error(new byte[0])).isEqualTo(new FieldError("file", "SIZE"));
    assertThat(error(new byte[LetterReference.MAX_BYTES + 1]))
        .isEqualTo(new FieldError("file", "SIZE"));
    assertThat(error("<html></html>".getBytes(StandardCharsets.UTF_8)))
        .isEqualTo(new FieldError("file", "FORMAT"));
    assertThat(error(LetterTestFiles.pdf(21, "x"))).isEqualTo(new FieldError("file", "PAGES"));
    assertThat(error(LetterTestFiles.pdfWithScript()))
        .isEqualTo(new FieldError("file", "ACTIVE_CONTENT"));
    assertThat(error("%PDF-1.7 kaputt".getBytes(StandardCharsets.UTF_8)))
        .isEqualTo(new FieldError("file", "UNREADABLE"));
  }
}
