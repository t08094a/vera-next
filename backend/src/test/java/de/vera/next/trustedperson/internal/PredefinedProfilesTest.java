package de.vera.next.trustedperson.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.internal.PredefinedProfiles.PredefinedProfile;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The given profiles for printing and PDF (036 FR-002; data-model.md). */
class PredefinedProfilesTest {

  /** The three profiles for printing in the order of issue #71. */
  @Test
  @DisplayName("Druck: Gesamtausdruck, Einzeldruck, Mandant und Vertrauensperson")
  void print() {
    assertThat(PredefinedProfiles.of(OutputKind.PRINT))
        .containsExactly(
            new PredefinedProfile("complete", "Gesamtausdruck", parts(3, 2)),
            new PredefinedProfile("single", "Einzeldruck", parts(1, 1)),
            new PredefinedProfile(
                "member-and-trusted-person", "Mandant und Vertrauensperson", parts(1, 1, 1, 1)));
  }

  /** The profile for PDF contains the stored document once. */
  @Test
  @DisplayName("PDF: Versicherungsschein und Inhalt")
  void pdf() {
    assertThat(PredefinedProfiles.of(OutputKind.PDF))
        .containsExactly(
            new PredefinedProfile(
                "certificate-and-contents", "Versicherungsschein und Inhalt", parts(1, 1)));
  }

  /**
   * Alternating certificate and contents.
   *
   * @param copies the copies of each part
   * @return the parts
   */
  private static List<OutputPart> parts(int... copies) {
    return java.util.stream.IntStream.range(0, copies.length)
        .mapToObj(i ->
            new OutputPart(
                i % 2 == 0 ? OutputDocument.CERTIFICATE : OutputDocument.CONTENTS, copies[i]))
        .toList();
  }
}
