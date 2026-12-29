package de.vera.next.mandate.internal.document;

import static de.vera.next.trustedperson.OutputDocument.CERTIFICATE;
import static de.vera.next.trustedperson.OutputDocument.CONTENTS;
import static de.vera.next.trustedperson.OutputDocument.PRIVACY_NOTICE;
import static de.vera.next.trustedperson.OutputDocument.RECEIPT;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.organisation.LetterheadValues;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Composes an output from the stored PDF (036 FR-010 to FR-013, SC-002 to SC-004; plan.md T-P4,
 * T-P6). Read back and drawn with PDFBox, not with the library that wrote it.
 */
class OutputComposerTest {

  private static final OutputProfile COMPLETE =
      new OutputProfile(
          List.of(new OutputPart(CERTIFICATE, 3), new OutputPart(CONTENTS, 2)), false);

  private static final OutputProfile ONCE =
      new OutputProfile(
          List.of(new OutputPart(CERTIFICATE, 1), new OutputPart(CONTENTS, 1)), false);

  private final OutputComposer composer = new OutputComposer();

  /** Every page looks exactly like the page of the stored document. */
  @Test
  @DisplayName("jede Seite in Bild, Maß und Text wie im gespeicherten Dokument")
  void pagesAsStored() throws Exception {
    byte[] stored = certificate();

    byte[] output = composer.compose(stored, Map.of(), COMPLETE);

    try (PDDocument before = Loader.loadPDF(stored);
        PDDocument after = Loader.loadPDF(output)) {
      List<Integer> expected = List.of(1, 1, 1, 2, 2);
      assertThat(before.getNumberOfPages()).isEqualTo(2);
      assertThat(after.getNumberOfPages()).isEqualTo(expected.size());
      for (int i = 0; i < expected.size(); i++) {
        int source = expected.get(i);
        assertThat(text(after, i + 1)).isEqualTo(text(before, source));
        assertThat(pixels(after, i)).isEqualTo(pixels(before, source - 1));
        assertThat(after.getPage(i).getMediaBox().toString())
            .isEqualTo(before.getPage(source - 1).getMediaBox().toString());
      }
      assertThat(after.getDocumentInformation().getTitle())
          .isEqualTo(before.getDocumentInformation().getTitle());
    }
  }

  /** The output contains no actions, forms or attachments (FR-013). */
  @Test
  @DisplayName("Ausgabe ohne aktive Inhalte")
  void noActiveContent() throws Exception {
    try (PDDocument output = Loader.loadPDF(composer.compose(certificate(), Map.of(), COMPLETE))) {
      assertThat(output.getDocumentCatalog().getOpenAction()).isNull();
      assertThat(output.getDocumentCatalog().getAcroForm()).isNull();
      assertThat(output.getDocumentCatalog().getNames()).isNull();
    }
  }

  /** The original order returns the stored bytes; the stored array is never changed. */
  @Test
  @DisplayName("ein Exemplar in ursprünglicher Folge: gespeicherte Datei Byte für Byte")
  void unchanged() {
    byte[] stored = certificate();
    byte[] copy = stored.clone();

    assertThat(composer.compose(stored, Map.of(), ONCE)).isEqualTo(copy);
    composer.compose(stored, Map.of(), COMPLETE);
    assertThat(stored).isEqualTo(copy);
  }

  /** Blank pages are empty and A4 (FR-011). */
  @Test
  @DisplayName("Leerseiten: leer, A4, nicht am Ende")
  void blankPages() throws Exception {
    byte[] output =
        composer.compose(certificate(), Map.of(), new OutputProfile(COMPLETE.parts(), true));

    try (PDDocument document = Loader.loadPDF(output)) {
      List<Integer> blank = new ArrayList<>();
      for (int page = 1; page <= document.getNumberOfPages(); page++) {
        if (text(document, page).isBlank()) {
          blank.add(page);
          PDRectangle size = document.getPage(page - 1).getMediaBox();
          assertThat(size.getWidth()).isCloseTo(595.3f, org.assertj.core.data.Offset.offset(0.5f));
          assertThat(size.getHeight()).isCloseTo(841.9f, org.assertj.core.data.Offset.offset(0.5f));
        }
      }
      assertThat(blank).containsExactly(2, 4, 6, 8);
      assertThat(document.getNumberOfPages()).isEqualTo(9);
    }
  }

  /** Stored document and annexes come together in the order of the profile (041 FR-023). */
  @Test
  @DisplayName("Anlagen und gespeichertes Dokument in der Abfolge des Profils, auch mit Leerseiten")
  void annexes() throws Exception {
    byte[] stored = certificate();
    Map<OutputDocument, byte[]> annexes = Map.of(PRIVACY_NOTICE, pages(3), RECEIPT, pages(1));
    List<OutputPart> parts =
        List.of(
            new OutputPart(RECEIPT, 1),
            new OutputPart(CERTIFICATE, 1),
            new OutputPart(PRIVACY_NOTICE, 2));

    try (PDDocument original = Loader.loadPDF(stored);
        PDDocument plain =
            Loader.loadPDF(composer.compose(stored, annexes, new OutputProfile(parts, false)));
        PDDocument duplex =
            Loader.loadPDF(composer.compose(stored, annexes, new OutputProfile(parts, true)))) {
      assertThat(plain.getNumberOfPages()).isEqualTo(1 + 1 + 3 + 3);
      assertThat(text(plain, 1)).contains("Seite 1, Zeile 0");
      assertThat(text(plain, 2)).isEqualTo(text(original, 1));
      assertThat(text(plain, 5)).contains("Seite 3, Zeile 0");
      assertThat(text(plain, 6)).contains("Seite 1, Zeile 0");
      assertThat(duplex.getNumberOfPages()).isEqualTo(2 + 2 + 4 + 3);
      assertThat(text(duplex, 2)).isBlank();
      assertThat(text(duplex, 3)).isEqualTo(text(original, 1));
    }
  }

  /** A single annex needs neither the stored document nor a copy (041 research R11). */
  @Test
  @DisplayName("eine Anlage allein: Byte für Byte, ohne gespeichertes Dokument")
  void singleAnnex() {
    byte[] annex = pages(2);

    assertThat(
            composer.compose(
                null,
                Map.of(PRIVACY_NOTICE, annex),
                new OutputProfile(List.of(new OutputPart(PRIVACY_NOTICE, 1)), true)))
        .isSameAs(annex);
  }

  /** The largest profile of a long document stays small and fast (SC-004). */
  @Test
  @DisplayName("20 Exemplare: höchstens 1 MB größer, höchstens 2 Sekunden")
  void largest() throws Exception {
    byte[] stored = pages(12);
    OutputProfile largest =
        new OutputProfile(
            List.of(
                new OutputPart(CONTENTS, 9),
                new OutputPart(CONTENTS, 9),
                new OutputPart(CONTENTS, 2)),
            true);

    long start = System.nanoTime();
    byte[] output = composer.compose(stored, Map.of(), largest);

    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    assertThat(output.length - stored.length).isLessThan(1_000_000);
    try (PDDocument document = Loader.loadPDF(output)) {
      assertThat(document.getNumberOfPages()).isEqualTo(20 * 11 + 19);
    }
  }

  /**
   * An insurance certificate with invented data, two pages.
   *
   * @return the PDF
   */
  private static byte[] certificate() {
    return new InsuranceDocument().sample("Beispielverein", LetterheadValues.defaults(), null);
  }

  /**
   * A document with numbered pages full of text.
   *
   * @param count the number of pages
   * @return the PDF
   */
  private static byte[] pages(int count) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4);
    PdfWriter.getInstance(document, out);
    document.open();
    for (int page = 1; page <= count; page++) {
      for (int line = 0; line < 40; line++) {
        document.add(new Paragraph("Seite " + page + ", Zeile " + line + ", Wert " + line * page));
      }
      document.newPage();
    }
    document.close();
    return out.toByteArray();
  }

  /**
   * The text of a page.
   *
   * @param document the document
   * @param page the page, from 1
   * @return the text
   * @throws java.io.IOException if it cannot be read
   */
  private static String text(PDDocument document, int page) throws java.io.IOException {
    PDFTextStripper stripper = new PDFTextStripper();
    stripper.setStartPage(page);
    stripper.setEndPage(page);
    return stripper.getText(document);
  }

  /**
   * The pixels of a drawn page.
   *
   * @param document the document
   * @param index the page, from 0
   * @return the colours
   * @throws java.io.IOException if it cannot be drawn
   */
  private static int[] pixels(PDDocument document, int index) throws java.io.IOException {
    BufferedImage image = new PDFRenderer(document).renderImageWithDPI(index, 72);
    return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
  }
}
