package de.vera.next.mandate.internal.document;

import static de.vera.next.trustedperson.OutputDocument.CERTIFICATE;
import static de.vera.next.trustedperson.OutputDocument.CONTENTS;
import static de.vera.next.trustedperson.OutputDocument.PRIVACY_NOTICE;
import static de.vera.next.trustedperson.OutputDocument.SEPA_MANDATE;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The order of the pages of an output (036 FR-010, FR-011, SC-002; 041 FR-022, FR-023). */
class OutputSequenceTest {

  private static final int BLANK = 0;

  private static final List<OutputPart> COMPLETE =
      List.of(new OutputPart(CERTIFICATE, 3), new OutputPart(CONTENTS, 2));

  /** Without blank pages the documents follow each other. */
  @Test
  @DisplayName("ohne Leerseiten: Dokumente in Abfolge und Anzahl")
  void withoutBlankPages() {
    assertThat(pages(new OutputProfile(COMPLETE, false), 1, 3))
        .containsExactly(1, 1, 1, 2, 3, 2, 3);
  }

  /** The example of data-model.md with three pages of contents. */
  @Test
  @DisplayName("Beispiel „Gesamtausdruck“ mit Leerseiten")
  void example() {
    assertThat(pages(new OutputProfile(COMPLETE, true), 1, 4))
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

    List<Integer> pages = pages(new OutputProfile(COMPLETE, true), certificatePages, pageCount);

    List<Integer> withoutBlank = new ArrayList<>(pages);
    withoutBlank.removeIf(page -> page == BLANK);
    assertThat(withoutBlank)
        .isEqualTo(pages(new OutputProfile(COMPLETE, false), certificatePages, pageCount));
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

  /** A document that does not apply leaves no gap, neither pages nor blank pages (041 FR-022). */
  @Test
  @DisplayName("ein Dokument, das entfällt, hinterlässt keine Lücke")
  void missingDocument() {
    OutputProfile profile =
        new OutputProfile(
            List.of(
                new OutputPart(CERTIFICATE, 1),
                new OutputPart(SEPA_MANDATE, 2),
                new OutputPart(PRIVACY_NOTICE, 1)),
            true);

    assertThat(
            OutputSequence.of(
                profile, Map.of(CERTIFICATE, List.of(1), PRIVACY_NOTICE, List.of(7, 8)), BLANK))
        .containsExactly(1, BLANK, 7, 8);
  }

  /**
   * The pages of a stored document with certificate and contents.
   *
   * @param profile the profile
   * @param certificatePages pages of the certificate
   * @param pageCount pages of the document
   * @return the numbers of the pages
   */
  private static List<Integer> pages(OutputProfile profile, int certificatePages, int pageCount) {
    Map<OutputDocument, List<Integer>> documents =
        Map.of(
            CERTIFICATE,
            IntStream.rangeClosed(1, certificatePages).boxed().toList(),
            CONTENTS,
            IntStream.rangeClosed(certificatePages + 1, pageCount).boxed().toList());
    return OutputSequence.of(profile, documents, BLANK);
  }
}
