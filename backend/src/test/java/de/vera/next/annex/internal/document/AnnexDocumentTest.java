package de.vera.next.annex.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.annex.AnnexCreditor.Payee;
import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.DebitAccount;
import de.vera.next.annex.internal.document.AnnexContent.DirectDebit;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The PDF of an annex (041 FR-002 to FR-007, plan T-A5, T-A6). Read back with PDFBox. */
class AnnexDocumentTest {

  private static final AnnexSubject SUBJECT =
      new AnnexSubject("Erika Beispiel", "Hofweg 3", "97070 Würzburg", 4711);

  private static final String EDITION = "Fassung 2 vom 28.12.2026";

  private final AnnexDocument document = new AnnexDocument();

  /**
   * Every annex shows organisation, title, member and edition on A4 and has no active content.
   *
   * @param kind the annex
   */
  @ParameterizedTest
  @EnumSource(AnnexKind.class)
  @DisplayName("Organisation, Titel, Mitglied, Text, Fassung; A4; keine aktiven Inhalte")
  void everyKind(AnnexKind kind) throws IOException {
    try (PDDocument pdf = create(content(kind, "Grüße, 10 € – „Text“"))) {
      assertThat(text(pdf, 1))
          .contains("Beispielverein", kind.title(), "Erika Beispiel", "Hofweg 3")
          .contains("97070 Würzburg", "4711", "Grüße, 10 € – „Text“", EDITION, "Seite 1 von 1");
      assertThat(pdf.getDocumentInformation().getTitle()).isEqualTo(kind.title() + " 4711");
      assertThat(pdf.getDocumentCatalog().getOpenAction()).isNull();
      assertThat(pdf.getDocumentCatalog().getAcroForm()).isNull();
      assertThat(pdf.getDocumentCatalog().getNames()).isNull();
      for (PDPage page : pdf.getPages()) {
        assertThat(page.getAnnotations()).isEmpty();
        assertThat(page.getCOSObject().containsKey(COSName.AA)).isFalse();
        assertThat(page.getMediaBox().getWidth()).isCloseTo(595.3f, Offset.offset(0.5f));
        assertThat(page.getMediaBox().getHeight()).isCloseTo(841.9f, Offset.offset(0.5f));
      }
    }
  }

  /** The markup takes effect; a bullet replaces the hyphen. */
  @Test
  @DisplayName("Auszeichnung wirkt, Zeichen der Auszeichnung erscheinen nicht")
  void markup() throws IOException {
    try (PDDocument pdf =
        create(content(AnnexKind.PRIVACY_NOTICE, "# Zwecke\nWozu.\n- erstens\n___"))) {
      assertThat(text(pdf, 1)).contains("Zwecke", "Wozu.", "• erstens").doesNotContain("# ", "___");
    }
  }

  /** Details of a member are never read as markup; what cannot be printed becomes „?“ (T-A6). */
  @Test
  @DisplayName("Angaben des Mandats wirken nie als Auszeichnung")
  void literalSubject() throws IOException {
    AnnexContent content =
        new AnnexContent(
            AnnexKind.PRIVACY_NOTICE,
            "Verein",
            new AnnexSubject("# Hof\n- Łukasz", "___", "12345 Ort", 1),
            EDITION,
            "Text",
            List.of(),
            null);
    try (PDDocument pdf = create(content)) {
      assertThat(text(pdf, 1)).contains("# Hof", "- ?ukasz", "___");
    }
  }

  /** A long text spreads over pages; each names annex, edition, mandate and number (FR-002). */
  @Test
  @DisplayName("Fuß mit Anlage, Fassung, Mandatsnummer und Seitenzahl auf jeder Seite")
  void footer() throws IOException {
    try (PDDocument pdf =
        create(content(AnnexKind.PRODUCT_INFORMATION, "Zeile\n".repeat(150) + "Ende"))) {
      int pages = pdf.getNumberOfPages();
      assertThat(pages).isGreaterThan(2);
      for (int page = 1; page <= pages; page++) {
        assertThat(text(pdf, page))
            .contains("Produktinformationsblatt, " + EDITION)
            .contains("Mandatsnummer 4711", "Seite " + page + " von " + pages);
      }
    }
  }

  /**
   * The number of pages is right wherever the text ends, also at the very end of a page (FR-002).
   */
  @Test
  @DisplayName("Seitenzahl stimmt auch, wenn der Text genau am Seitenende aufhört")
  void pageCount() throws IOException {
    for (int lines = 40; lines <= 160; lines++) {
      String text = "Zeile\n".repeat(lines) + "Ende";
      try (PDDocument pdf = create(content(AnnexKind.PRODUCT_INFORMATION, text))) {
        int pages = pdf.getNumberOfPages();
        assertThat(text(pdf, pages))
            .as("%d lines", lines)
            .contains("Seite " + pages + " von " + pages);
      }
    }
  }

  /** The receipt lists the other annexes and has fields for both signatures (FR-006). */
  @Test
  @DisplayName("Empfangsbestätigung: Unterlagen mit Fassung und zwei Unterschriften")
  void receipt() throws IOException {
    AnnexContent content =
        new AnnexContent(
            AnnexKind.RECEIPT,
            "Verein",
            SUBJECT,
            EDITION,
            "Erhalten.",
            List.of("Produktinformationsblatt, Fassung 1 vom 01.12.2026"),
            null);
    try (PDDocument pdf = create(content)) {
      assertThat(text(pdf, 1))
          .contains("• Produktinformationsblatt, Fassung 1 vom 01.12.2026", "Ort, Datum")
          .contains("Unterschrift Versicherungsnehmer", "Unterschrift Vertrauensperson");
    }
  }

  /** Signature fields are never torn from each other, wherever the text ends. */
  @Test
  @DisplayName("Unterschriften bleiben zusammen auf einer Seite")
  void signaturesTogether() throws IOException {
    for (int lines = 30; lines < 60; lines++) {
      try (PDDocument pdf = create(content(AnnexKind.RECEIPT, "Zeile\n".repeat(lines) + "Ende"))) {
        String last = text(pdf, pdf.getNumberOfPages());
        assertThat(last)
            .as("%d Zeilen", lines)
            .contains("Unterschrift Versicherungsnehmer", "Unterschrift Vertrauensperson");
      }
    }
  }

  /** Only receipt and SEPA form ask for a signature (FR-005). */
  @Test
  @DisplayName("Übrige Anlagen ohne Unterschriftsfelder")
  void noSignatures() throws IOException {
    for (AnnexKind kind :
        List.of(
            AnnexKind.PRODUCT_INFORMATION,
            AnnexKind.CONSULTATION_RECORD,
            AnnexKind.PRIVACY_NOTICE)) {
      try (PDDocument pdf = create(content(kind, "Text"))) {
        assertThat(text(pdf, 1)).doesNotContain("Unterschrift", "Ort, Datum");
      }
    }
  }

  /** The SEPA form shows payee and account (FR-007). */
  @Test
  @DisplayName("SEPA: Zahlungsempfänger, Gläubiger-ID, Mandatsreferenz, Konto, Unterschrift")
  void directDebitMandate() throws IOException {
    DirectDebit debit =
        new DirectDebit(
            new Payee("Beispielverein e.V.", "DE98ZZZ09999999999"),
            new DebitAccount("Max Beispiel", "DE89370400440532013000", "Beispielbank", "COBADEFF"));
    try (PDDocument pdf = create(sepa(debit))) {
      assertThat(text(pdf, 1))
          .contains("Beispielverein e.V.", "DE98ZZZ09999999999", "Mandatsreferenz", "4711")
          .contains("Wiederkehrende Zahlung", "Max Beispiel", "DE89 3704 0044 0532 0130 00")
          .contains("Beispielbank", "COBADEFF", "Ort, Datum", "Unterschrift Kontoinhaber");
    }
  }

  /** Without a known bank the fields stay empty; nothing else changes (Edge Cases). */
  @Test
  @DisplayName("SEPA ohne bekannte Bank: Felder bleiben leer")
  void unknownBank() throws IOException {
    DirectDebit debit =
        new DirectDebit(
            new Payee("Verein", "DE98ZZZ09999999999"),
            new DebitAccount("Max Beispiel", "DE89370400440532013000", null, null));
    try (PDDocument pdf = create(sepa(debit))) {
      assertThat(text(pdf, 1)).contains("BIC", "Bank").doesNotContain("null");
    }
  }

  /** Values that must not appear in logs stay out of {@code toString} (FR-032). */
  @Test
  @DisplayName("toString nennt weder Name noch IBAN noch Text")
  void safeToString() {
    DebitAccount account = new DebitAccount("Max Beispiel", "DE89370400440532013000", null, null);
    AnnexContent content =
        sepa(new DirectDebit(new Payee("Verein", "DE98ZZZ09999999999"), account));

    assertThat(content + " " + SUBJECT + " " + account)
        .doesNotContain("Erika", "Hofweg", "Max", "DE89", "geheim");
  }

  /**
   * An annex with a given text.
   *
   * @param kind the annex
   * @param text the text
   * @return the content
   */
  private static AnnexContent content(AnnexKind kind, String text) {
    return new AnnexContent(kind, "Beispielverein", SUBJECT, EDITION, text, List.of(), null);
  }

  /**
   * A SEPA form.
   *
   * @param debit payee and account
   * @return the content
   */
  private static AnnexContent sepa(DirectDebit debit) {
    return new AnnexContent(
        AnnexKind.SEPA_MANDATE, "Verein", SUBJECT, EDITION, "geheim", List.of(), debit);
  }

  /**
   * Creates and reads a PDF.
   *
   * @param content the content
   * @return the PDF
   * @throws IOException if it cannot be read
   */
  private PDDocument create(AnnexContent content) throws IOException {
    return Loader.loadPDF(document.create(content));
  }

  /**
   * The text of a page.
   *
   * @param pdf the PDF
   * @param page the page, from 1
   * @return the text
   * @throws IOException if it cannot be read
   */
  private static String text(PDDocument pdf, int page) throws IOException {
    PDFTextStripper stripper = new PDFTextStripper();
    stripper.setStartPage(page);
    stripper.setEndPage(page);
    return stripper.getText(pdf);
  }
}
