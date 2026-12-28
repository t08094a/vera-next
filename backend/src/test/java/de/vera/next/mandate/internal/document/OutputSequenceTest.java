package de.vera.next.mandate.internal.document;

import static de.vera.next.mandate.internal.document.OutputSequence.BLANK;
import static de.vera.next.trustedperson.OutputDocument.CERTIFICATE;
import static de.vera.next.trustedperson.OutputDocument.CONTENTS;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The order of the pages of an output (036 FR-010 to FR-012, SC-002). */
class OutputSequenceTest {

  private static final List<OutputPart> COMPLETE =
      List.of(new OutputPart(CERTIFICATE, 3), new OutputPart(CONTENTS, 2));

  /** Without blank pages the documents follow each other. */
  @Test
  @DisplayName("ohne Leerseiten: Dokumente in Abfolge und Anzahl")
  void withoutBlankPages() {
    assertThat(OutputSequence.of(new OutputProfile(COMPLETE, false), 1, 3))
        .containsExactly(1, 1, 1, 2, 3, 2, 3);
  }

  /** The example of data-model.md with three pages of contents. */
  @Test
  @DisplayName("Beispiel „Gesamtausdruck“ mit Leerseiten")
  void example() {
    assertThat(OutputSequence.of(new OutputProfile(COMPLETE, true), 1, 4))
        .containsExactly(1, BLANK, 1, BLANK, 1, BLANK, 2, 3, 4, BLANK, 2, 3, 4);
  }

  /**
   * With blank pages every copy starts on a front side, whatever its number of pages; nothing
   * follows the last copy, and no blank page is superfluous.
   *
   * @param certificatePages pages of the certificate
   * @param contentsPages pages of the contents
   */
  @ParameterizedTest
  @CsvSource({"1,1", "1,2", "1,3", "1,4", "2,1", "2,2", "2,3", "2,4", "3,1", "3,2", "3,3", "3,4"})
  @DisplayName("mit Leerseiten beginnt jedes Exemplar auf einer Vorderseite")
  void frontSides(int certificatePages, int contentsPages) {
    int pageCount = certificatePages + contentsPages;

    List<Integer> pages =
        OutputSequence.of(new OutputProfile(COMPLETE, true), certificatePages, pageCount);

    List<Integer> withoutBlank = new ArrayList<>(pages);
    withoutBlank.removeIf(page -> page == BLANK);
    assertThat(withoutBlank)
        .isEqualTo(
            OutputSequence.of(new OutputProfile(COMPLETE, false), certificatePages, pageCount));
    for (int index = 0; index < pages.size(); index++) {
      int page = pages.get(index);
      if (page == 1 || page == certificatePages + 1) {
        assertThat(index % 2).as("Seite %d an Stelle %d", page, index).isZero();
      }
      if (page == BLANK) {
        assertThat(index % 2).as("Leerseite an Stelle %d", index).isOne();
      }
    }
    assertThat(pages.getLast()).isEqualTo(pageCount);
  }

  /** Only the original order without blank page counts as unchanged. */
  @Test
  @DisplayName("unverändert nur bei genau 1 bis n")
  void unchanged() {
    assertThat(OutputSequence.unchanged(List.of(1, 2, 3), 3)).isTrue();
    assertThat(OutputSequence.unchanged(List.of(1, 2), 3)).isFalse();
    assertThat(OutputSequence.unchanged(List.of(1, BLANK, 2, 3), 3)).isFalse();
    assertThat(OutputSequence.unchanged(List.of(2, 3, 1), 3)).isFalse();
  }
}
