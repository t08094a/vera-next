package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.SignedCertificates.SignedCertificateFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of the content of a signed certificate (044 FR-037, FR-050). */
class SignedCertificateFileTest {

  /** Two files are equal by their bytes, and no text contains them. */
  @Test
  @DisplayName("Vergleich über den Inhalt, Textform ohne Inhalt")
  void comparedByContent() {
    SignedCertificateFile file = file("application/pdf", 65);

    assertThat(file)
        .isEqualTo(file("application/pdf", 65))
        .hasSameHashCodeAs(file("application/pdf", 65));
    assertThat(file)
        .isNotEqualTo(file("application/pdf", 66))
        .isNotEqualTo(file("image/jpeg", 65))
        .isNotEqualTo("application/pdf");
    assertThat(file).hasToString("SignedCertificateFile[application/pdf, 1 bytes]");
  }

  /**
   * A file with one byte.
   *
   * @param mediaType the format
   * @param content the byte
   * @return the file
   */
  private static SignedCertificateFile file(String mediaType, int content) {
    return new SignedCertificateFile(mediaType, new byte[] {(byte) content});
  }
}
