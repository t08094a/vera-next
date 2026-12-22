package de.vera.next.mandate.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.organisation.LetterheadValues;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The insurance certificate as PDF (021 FR-001 to FR-010, FR-019; tasks.md T012, T019). The text is
 * read back with PDFBox.
 */
class InsuranceDocumentTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  private static final Instant CLOSED = Instant.parse("2026-12-22T09:15:00Z");

  private final InsuranceDocument builder = new InsuranceDocument();

  /** Page 1 holds every block in the order of the old system, A4 portrait, one page. */
  @Test
  @DisplayName("Seite 1: Blöcke in Reihenfolge, A4 hoch, Benutzerkennung, Bank, ohne Fax")
  void firstPage() throws Exception {
    byte[] pdf = builder.create(input(content(positions(), "Bemerkung für das Mitglied")));
    String sample = System.getenv("VERA_SAMPLE_PDF");
    if (sample != null) {
      java.nio.file.Files.write(java.nio.file.Path.of(sample), pdf);
    }

    try (PDDocument document = Loader.loadPDF(pdf)) {
      PDRectangle size = document.getPage(0).getMediaBox();
      assertThat(size.getWidth()).isCloseTo(595.3f, org.assertj.core.data.Offset.offset(0.5f));
      assertThat(size.getHeight()).isCloseTo(841.9f, org.assertj.core.data.Offset.offset(0.5f));
      String first = page(document, 1);
      assertThat(first)
          .containsSubsequence(
              "Beispielverein",
              "www.beispielverein.de",
              "Versicherungsschein",
              "Vorstand: Max Vorsitz",
              "Inhaltsversicherung auf Gegenseitigkeit",
              "des Vertrages: Neuaufnahme",
              "Versicherungsnehmer",
              "Hof Müller",
              "10042",
              "e2e.vertrauen",
              "Musterweg 1",
              "80331",
              "München",
              "DE89 3704 0044 0532 0130 00",
              "Beispielbank, COBADEFFXXX",
              "Bemerkung für das Mitglied",
              // The text extraction may split the first letter of a paragraph („A lle“).
              "lle Werte gerundet auf ganze Euro",
              "1) Erntewert/Vorräte aus alter Ernte 43.200 €",
              "5) Vorsorgeversicherung (10,9 %) 20.000 €",
              "Gesamte Versicherungssumme neu 183.200 €",
              "Gesamte Versicherungssumme alt 0 €",
              "§35 unserer Satzungen",
              "Ich bestätige hiermit",
              "Datum, Unterschrift (Vertrauensperson)",
              "Datum, Unterschrift (Versicherungsnehmer)",
              "1. Vorsitzender: Max Vorsitz");
      // Right of the sums: the lines „darunter“ (FR-004).
      assertThat(first)
          .contains("darunter:")
          .contains("1. Vorräte aus alter Ernte 1.200 €")
          .contains("davon Mähdrescher 45.000 €")
          .contains("davon Schlepper über 50.000 € 0 €");
      assertThat(first).doesNotContain("Fax").doesNotContain("interne Notiz");
      assertThat(page(document, 2)).contains("Inhalt");
      assertThat(document.getDocumentInformation().getCreationDate().toInstant()).isEqualTo(CLOSED);
      assertThat(document.getDocumentCatalog().getOpenAction()).isNull();
      assertThat(document.getDocumentCatalog().getAcroForm()).isNull();
      assertThat(document.getDocumentCatalog().getNames()).isNull();
    }
  }

  /** The longest allowed inputs still fit on page 1 (Jochen 2026-12-22). */
  @Test
  @DisplayName("Seite 1 bleibt eine Seite mit 2.000 Zeichen Bemerkung und 200 Zeichen Name")
  void firstPageWithLongestInputs() throws Exception {
    MandateContent content = content(positions(), "Langer Text ".repeat(166) + "Ende");
    MandateContent longName =
        new MandateContent(
            new MandateContent.Policyholder("N".repeat(200), content.policyholder().contact()),
            content.address(),
            content.directDebit(),
            content.bankAccount(),
            content.validFrom(),
            content.memberSince(),
            content.publicNote(),
            content.internalNote(),
            content.vatDeductible(),
            content.insuredSums(),
            content.positions(),
            content.groups(),
            content.buildings(),
            content.commercialOperation());
    try (PDDocument document = Loader.loadPDF(builder.create(input(longName)))) {
      String first = page(document, 1);
      assertThat(first).contains("Ende").contains("Datum, Unterschrift (Versicherungsnehmer)");
      assertThat(page(document, 2)).startsWith("Beispielverein").contains("Inhalt");
    }
  }

  /** The contents: sums, groups with letters, details, no empty group, no internal note. */
  @Test
  @DisplayName("Inhalt: Summen, Gruppen mit Buchstaben, Detailzeilen, leere Gruppe fehlt")
  void contents() throws Exception {
    try (PDDocument document = Loader.loadPDF(builder.create(input(content(positions(), null))))) {
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setSortByPosition(true);
      String text = stripper.getText(document);
      String contents = text.substring(text.indexOf("Inhalt"));
      assertThat(contents)
          .containsSubsequence(
              "1) Erntewert/Vorräte aus alter Ernte",
              "Weizen",
              "21 ha à 50 dt zu 40 EUR pro dt",
              "2a) Totes Inventar",
              "a) Ernte",
              "Mähdrescher Claas",
              "Fabrikat/Typ: Claas Lexion",
              "Summe Ernte",
              "b) Fuhrpark",
              "Schlepper",
              "Kennzeichen: AB-C 12",
              "Anzahl: 2 à 30.000 EUR",
              "Kommentar: neu bereift",
              "Summe 2a) Totes Inventar",
              "5) Vorsorgeversicherung",
              "Gesamte Versicherungssumme neu",
              "Gesamte Versicherungssumme alt");
      assertThat(contents).doesNotContain("Leere Gruppe").doesNotContain("interne Notiz");
      assertThat(text).contains("Seite 2 von 2");
    }
  }

  /** 200 positions break cleanly: header and footer on every page, nothing split. */
  @Test
  @DisplayName("200 Positionen: Kopf „Inhalt“ und Fußzeile auf jeder Seite, Seite n von m")
  void manyPositions() throws Exception {
    List<Position> positions = new ArrayList<>();
    for (int i = 0; i < 200; i++) {
      positions.add(
          general("p" + i, "deadStock", "Gerät " + i, "100", "Kommentar zu Gerät " + i, null));
    }
    long start = System.nanoTime();
    byte[] pdf = builder.create(input(content(positions, null)));
    assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(5_000);
    try (PDDocument document = Loader.loadPDF(pdf)) {
      int pages = document.getNumberOfPages();
      assertThat(pages).isGreaterThan(3);
      for (int n = 2; n <= pages; n++) {
        String text = page(document, n);
        assertThat(text).contains("Inhalt").contains("Seite " + n + " von " + pages);
        assertThat(text).contains("Positionen: 200").contains("Mandat 10042");
      }
      for (int n = 2; n < pages; n++) {
        String text = page(document, n);
        String body = text.substring(0, text.lastIndexOf("Hof Müller")).strip();
        String last = body.substring(body.lastIndexOf('\n') + 1);
        // A position never ends a page without its comment line (FR-006).
        assertThat(last).as("Seite " + n).doesNotMatch("Gerät \\d+ 100 €");
      }
    }
  }

  // ---------------------------------------------------------------- data

  /** A head that does not fit is never shortened: the document is refused (FR-020). */
  @Test
  @DisplayName("Kopf passt nicht: LetterheadTooLongException statt Kürzung")
  void headerTooLong() {
    DocumentInput normal = input(content(positions(), "Bemerkung"));
    LetterheadValues letterhead = normal.letterhead();
    LetterheadValues longBoard =
        new LetterheadValues(
            letterhead.website(),
            letterhead.managerName(),
            letterhead.officeAddress(),
            letterhead.officePhone(),
            letterhead.chairman(),
            String.join("\n", java.util.Collections.nCopies(15, "Vorstandsmitglied Mustermann")),
            letterhead.bankAccountHolder(),
            letterhead.bankIban(),
            letterhead.bankName(),
            letterhead.mutualityText(),
            letterhead.taxNoticeText(),
            letterhead.receiptText());

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> builder.sample("Beispielverein", longBoard))
        .isInstanceOf(de.vera.next.organisation.LetterheadTooLongException.class)
        .extracting("part")
        .isEqualTo(de.vera.next.organisation.LetterheadTooLongException.Part.HEADER);
  }

  /**
   * The sample shows the letterhead with invented data on two pages (FR-020).
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Probedokument: Briefkopf mit erfundenen Daten, zwei Seiten")
  void sample() throws Exception {
    byte[] pdf = builder.sample("Beispielverein", input(content(positions(), "")).letterhead());
    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isEqualTo(2);
      assertThat(page(document, 1)).contains("Beispielverein").contains("Probedokument");
    }
  }

  /**
   * The text of one page in reading order.
   *
   * @param document the document
   * @param number the page, from 1
   * @return the text
   * @throws Exception if the PDF cannot be read
   */
  private static String page(PDDocument document, int number) throws Exception {
    PDFTextStripper stripper = new PDFTextStripper();
    stripper.setSortByPosition(true);
    stripper.setStartPage(number);
    stripper.setEndPage(number);
    return stripper.getText(document);
  }

  /**
   * The input with an invented letterhead and association.
   *
   * @param content the content
   * @return the input
   */
  private static DocumentInput input(MandateContent content) {
    return new DocumentInput(
        "Beispielverein",
        new LetterheadValues(
            "www.beispielverein.de",
            "Erika Geschäft",
            "Hauptstraße 1\n91999 Musterdorf",
            "09999 1234",
            "Max Vorsitz",
            "Anna Zweit",
            "Beispielverein",
            "DE02120300000000202051",
            "Vereinsbank",
            LetterheadValues.DEFAULT_MUTUALITY_TEXT,
            LetterheadValues.DEFAULT_TAX_NOTICE_TEXT,
            LetterheadValues.DEFAULT_RECEIPT_TEXT),
        10042,
        1,
        VersionKind.NEW,
        LocalDate.of(2026, 1, 1),
        CLOSED,
        content,
        content.insuredSums().total(),
        ZERO,
        "e2e.vertrauen",
        "Beispielbank",
        "COBADEFFXXX",
        new BigDecimal("50000"));
  }

  /**
   * An invented content with groups, two buildings and these positions.
   *
   * @param positions the positions
   * @param publicNote the public remark of the mandate
   * @return the content
   */
  private static MandateContent content(List<Position> positions, String publicNote) {
    List<PositionGroup> groups =
        List.of(
            new PositionGroup(
                "g1", "deadStock", GroupKind.GENERAL, "Ernte", 1, Instant.EPOCH, null),
            new PositionGroup(
                "g2", "deadStock", GroupKind.GENERAL, "Fuhrpark", 2, Instant.EPOCH, null),
            new PositionGroup(
                "g3", "deadStock", GroupKind.GENERAL, "Leere Gruppe", 3, Instant.EPOCH, null));
    MandateContent empty =
        new MandateContent(
            new MandateContent.Policyholder(
                "Hof Müller", new MandateContent.Contact("089 1", null, "hof@example.org")),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            true,
            new MandateContent.BankAccount("Hof Müller", "DE89370400440532013000"),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2010, 5, 1),
            publicNote,
            "interne Notiz",
            null,
            new MandateContent.InsuredSums(
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                new BigDecimal("20000"),
                new BigDecimal("5000"),
                new BigDecimal("10000")));
    return empty.withBuildings(List.of(Building.first()), groups, positions);
  }

  /**
   * Invented positions of all kinds that appear in the contents.
   *
   * @return the positions
   */
  private static List<Position> positions() {
    return List.of(
        new Position(
            "h1",
            PositionKind.HARVEST,
            "harvestValue",
            "Weizen",
            new BigDecimal("42000"),
            1,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new HarvestDetails(
                CropType.GRAIN,
                new BigDecimal("21"),
                new BigDecimal("50"),
                null,
                null,
                new BigDecimal("40")),
            Instant.EPOCH,
            null),
        new Position(
            "h2",
            PositionKind.HARVEST,
            "harvestValue",
            "Vorräte",
            new BigDecimal("1200"),
            1,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            new HarvestDetails(CropType.OLD_HARVEST_STOCKS, null, null, null, null, null),
            Instant.EPOCH,
            null),
        new Position(
            "m1",
            PositionKind.MACHINE,
            "deadStock",
            "Mähdrescher Claas",
            new BigDecimal("45000"),
            1,
            null,
            null,
            "interne Notiz",
            null,
            null,
            null,
            new MachineDetails("Claas", "Lexion", null, null, null, MachineType.COMBINE_HARVESTER),
            null,
            null,
            Instant.EPOCH,
            "g1"),
        new Position(
            "v1",
            PositionKind.VEHICLE,
            "deadStock",
            "Schlepper",
            new BigDecimal("30000"),
            2,
            null,
            null,
            null,
            "neu bereift",
            null,
            new VehicleDetails("AB-C 12", "Fendt", "724", VehicleType.TRACTOR, null, null),
            null,
            null,
            null,
            Instant.EPOCH,
            "g2"));
  }

  /**
   * A general position.
   *
   * @param id the ID
   * @param sum the sum
   * @param title the title
   * @param amount the amount
   * @param publicNote the public remark
   * @param groupId the group, or {@code null} for none
   * @return the position
   */
  private static Position general(
      String id, String sum, String title, String amount, String publicNote, String groupId) {
    return new Position(
        id,
        PositionKind.GENERAL,
        sum,
        title,
        new BigDecimal(amount),
        1,
        null,
        null,
        "interne Notiz",
        publicNote,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH,
        groupId);
  }
}
