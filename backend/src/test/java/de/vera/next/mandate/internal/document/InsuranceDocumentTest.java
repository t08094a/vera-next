package de.vera.next.mandate.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.PolicyholderChange;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.LogoNotDrawableException;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The insurance certificate as PDF (021 FR-001 to FR-010, FR-019; tasks.md T012, T019). The text is
 * read back with PDFBox.
 */
class InsuranceDocumentTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  private static final Instant CLOSED = Instant.parse("2026-12-22T09:15:00Z");

  /** A link of usual length with an invented signature (047 research R3). */
  private static final String CHECK_LINK =
      "https://vera.example.org/pruefung#10042.1.00112233445566778899AABBCCDDEEFF";

  private final InsuranceDocument builder = new InsuranceDocument();

  /** Page 1 holds every block in the order of the old system, A4 portrait, one page. */
  @Test
  @DisplayName("Seite 1: Blöcke in Reihenfolge, A4 hoch, Vertrauensperson, Bank, ohne Fax")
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
              "Huber GbR, Hans Huber",
              "10042",
              "Erika Vertrauen",
              "09123 777",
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
    try (PDDocument document = Loader.loadPDF(builder.create(longestInput()))) {
      String first = page(document, 1);
      assertThat(first).contains("Ende").contains("Datum, Unterschrift (Versicherungsnehmer)");
      // 028: company and name together, 200 characters with the separators, complete.
      assertThat(first.chars().filter(c -> c == 'G').count()).isGreaterThanOrEqualTo(100);
      assertThat(first.chars().filter(c -> c == 'N').count()).isGreaterThanOrEqualTo(96);
      // 023: the longest details of the trusted person complete and without cut (FR-003).
      // The extraction mixes the columns line by line, so count the characters of name and e-mail.
      assertThat(first.chars().filter(c -> c == 'Q').count()).isEqualTo(200);
      assertThat(first.chars().filter(c -> c == 'q').count()).isEqualTo(242);
      assertThat(first).contains("Mobil Vertrauensperson").contains("@example.org");
      assertThat(page(document, 2)).startsWith("Beispielverein").contains("Inhalt");
    }
  }

  /**
   * The input with the longest allowed remark, names and details of the trusted person.
   *
   * @return the input
   */
  private static DocumentInput longestInput() {
    MandateContent content = content(positions(), "Langer Text ".repeat(166) + "Ende");
    MandateContent longName =
        new MandateContent(
            new MandateContent.Policyholder(
                "G".repeat(100), "V", "N".repeat(96), content.policyholder().contact()),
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
    TrustedPersonLine longest =
        new TrustedPersonLine(
            "Q".repeat(200), "1".repeat(30), "2".repeat(30), "q".repeat(242) + "@example.org");
    return input(longName, longest);
  }

  /** 045 FR-008: a reduction to 0,00 € says from when there is no cover, a usual version never. */
  @Test
  @DisplayName("045: Satz zum Ende des Versicherungsschutzes, auch mit den längsten Eingaben")
  void endOfCover() throws Exception {
    DocumentInput usual = longestInput();

    try (PDDocument document = Loader.loadPDF(builder.create(reducedToZero(usual)))) {
      // The extraction puts spaces into words that start with a capital, so compare without them.
      assertThat(page(document, 1).replace(" ", ""))
          .contains("Abdem01.01.2026bestehtkeinVersicherungsschutzmehr.")
          .contains("AlleWertegerundetaufganzeEuro")
          .contains("Datum,Unterschrift(Versicherungsnehmer)");
      assertThat(page(document, 2)).contains("Inhalt");
    }
    assertThat(firstPage(usual)).doesNotContain("kein Versicherungsschutz");
  }

  /**
   * The input as version 2 that reduces the mandate to 0,00 €.
   *
   * @param input the input
   * @return the changed input
   */
  private static DocumentInput reducedToZero(DocumentInput input) {
    return new DocumentInput(
        input.organisationName(),
        input.letterhead(),
        input.logo(),
        input.mandateNumber(),
        2,
        VersionKind.DECREASE,
        input.validFrom(),
        input.closedAt(),
        input.content().withoutInsuredValues(),
        ZERO,
        input.totalSumNew(),
        input.trustedPerson(),
        input.bankName(),
        input.bic(),
        input.tractorLimit(),
        input.checkLink());
  }

  /**
   * Mobile and e-mail of the trusted person stand in a row of their own below her phone, only the
   * filled ones; without both there is no row (023 FR-003).
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Vertrauensperson: Zeile mit E-Mail und Mobil nur mit gefüllten Angaben")
  void trustedPersonContactRow() throws Exception {
    MandateContent content = content(positions(), "Bemerkung");

    String both =
        firstPage(
            input(
                content,
                new TrustedPersonLine(
                    "Erika Vertrauen", "09123 777", "0171 555", "erika@example.org")));
    String onlyMobile =
        firstPage(
            input(
                content, new TrustedPersonLine("Erika Vertrauen", "09123 777", "0171 555", null)));
    String onlyEmail =
        firstPage(
            input(
                content,
                new TrustedPersonLine("Erika Vertrauen", "09123 777", null, "erika@example.org")));
    String none = firstPage(input(content));

    assertThat(both)
        .containsSubsequence(
            "Erika Vertrauen",
            "09123 777",
            "E-Mail Vertrauensperson",
            "Mobil Vertrauensperson",
            "erika@example.org",
            "0171 555",
            "Straße");
    assertThat(onlyMobile)
        .contains("Mobil Vertrauensperson")
        .doesNotContain("E-Mail Vertrauensperson");
    assertThat(onlyEmail)
        .contains("E-Mail Vertrauensperson")
        .doesNotContain("Mobil Vertrauensperson");
    assertThat(none)
        .doesNotContain("Mobil Vertrauensperson")
        .doesNotContain("E-Mail Vertrauensperson");
  }

  /**
   * Characters the font cannot show appear as „?“ (021 FR-008), also for the trusted person.
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Vertrauensperson: nicht darstellbare Zeichen als „?“")
  void trustedPersonUnprintable() throws Exception {
    String first =
        firstPage(
            input(
                content(positions(), "Bemerkung"),
                new TrustedPersonLine("Erika \u4e2d Vertrauen", "09123 777", null, null)));

    assertThat(first).contains("Erika ? Vertrauen");
  }

  /**
   * The text of page 1 of a created PDF.
   *
   * @param input the input
   * @return the text
   * @throws Exception if the PDF cannot be read
   */
  private String firstPage(DocumentInput input) throws Exception {
    try (PDDocument document = Loader.loadPDF(builder.create(input))) {
      return page(document, 1);
    }
  }

  /** 042 FR-007: the version with a change of policyholder says so, without reason or old name. */
  @Test
  @DisplayName("042: Hinweis auf den Wechsel nur auf der Version mit dem Wechsel")
  void policyholderChange() throws Exception {
    MandateContent content = content(List.of(), "Hinweis");
    for (int changedIn : List.of(1, 2)) {
      PolicyholderChange change =
          new PolicyholderChange(
              changedIn,
              PolicyholderChange.Reason.INHERITANCE,
              LocalDate.of(2026, 1, 1),
              null,
              null,
              new PolicyholderChange.Holder(
                  new MandateContent.Policyholder(null, null, "Altbauer-Testhof", null),
                  content.address(),
                  false,
                  null));

      String text = firstPage(input(content.withHolder(content.holder(), List.of(change))));

      assertThat(text.contains("Neuaufnahme, Wechsel des Versicherungsnehmers"))
          .as("Version " + changedIn)
          .isEqualTo(changedIn == 1);
      assertThat(text).doesNotContain("Altbauer").doesNotContain("Erbfall");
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
      assertThat(text).contains("Seite 1 von 1");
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
        assertThat(text).contains("Inhalt").contains("Seite " + (n - 1) + " von " + (pages - 1));
        assertThat(text).contains("Positionen: 200").contains("Mandat 10042");
      }
      for (int n = 2; n < pages; n++) {
        String text = page(document, n);
        String body = text.substring(0, text.lastIndexOf("Huber GbR, Hans Huber")).strip();
        String last = body.substring(body.lastIndexOf('\n') + 1);
        // A position never ends a page without its comment line (FR-006).
        assertThat(last).as("Seite " + n).doesNotMatch("Gerät \\d+ 100 €");
      }
    }
  }

  /**
   * Only the pages of the contents have a number and count (FR-007, Jochen 2026-12-29). It is right
   * wherever the contents end, also at the very end of a page.
   */
  @Test
  @DisplayName("Nur der Inhalt zählt Seiten, auch wenn er genau am Seitenende aufhört")
  void pageCount() throws Exception {
    for (int count = 30; count <= 100; count++) {
      List<Position> positions = new ArrayList<>();
      for (int i = 0; i < count; i++) {
        positions.add(general("p" + i, "deadStock", "Gerät " + i, "100", null, null));
      }
      try (PDDocument document = Loader.loadPDF(builder.create(input(content(positions, null))))) {
        int contents = document.getNumberOfPages() - 1;
        assertThat(page(document, 1)).doesNotContainPattern("Seite \\d");
        assertThat(page(document, contents + 1))
            .as("%d positions", count)
            .containsPattern("Seite " + contents + " von " + contents + "\\b");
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
            () -> builder.sample("Beispielverein", longBoard, null))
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
    byte[] pdf =
        builder.sample("Beispielverein", input(content(positions(), "")).letterhead(), null);
    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isEqualTo(2);
      assertThat(page(document, 1)).contains("Beispielverein").contains("Probedokument");
    }
  }

  /** Every page of certificate and contents carries the same QR code, without text (047 FR-001). */
  @Test
  @DisplayName("047: derselbe QR-Code auf jeder Seite, kein Prüfcode als Text")
  void checkCodeOnEveryPage() throws Exception {
    List<Position> many = new ArrayList<>();
    for (int i = 0; i < 200; i++) {
      many.add(general("p" + i, "deadStock", "Gerät " + i, "100", null, null));
    }
    byte[] pdf = builder.create(input(content(many, "")));

    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isGreaterThan(3);
      for (int page = 1; page <= document.getNumberOfPages(); page++) {
        assertThat(QrCodes.read(pdf, page)).as("Seite " + page).isEqualTo(CHECK_LINK);
      }
      assertThat(new PDFTextStripper().getText(document)).doesNotContain("00112233", "pruefung#");
    }
  }

  /** The code fills the area kept free by 021 FR-010 with a quiet zone of four modules (FR-004). */
  @Test
  @DisplayName("047: Lage oben rechts, 62 pt breit, vier Module Ruhezone, Fehlerkorrektur M")
  void checkCodeArea() throws Exception {
    java.awt.image.BufferedImage image =
        QrCodes.render(builder.create(input(content(positions(), ""))), 1, 288);
    int unit = 4;
    int left = Math.round((595.3f - 42 - 62) * unit);
    int top = 30 * unit;
    int size = 62 * unit;
    int quiet = 4 * size / 37;

    for (int offset = 2; offset < quiet; offset++) {
      for (int along = -quiet + 2; along < size + quiet - 2; along++) {
        assertThat(QrCodes.isLight(image, left + along, top - offset)).isTrue();
        assertThat(QrCodes.isLight(image, left + along, top + size + offset)).isTrue();
        assertThat(QrCodes.isLight(image, left - offset, top + along)).isTrue();
        assertThat(QrCodes.isLight(image, left + size + offset, top + along)).isTrue();
      }
    }
    assertThat(QrCodes.isLight(image, left + 4, top + 4)).as("Ecke des Suchmusters").isFalse();
    assertThat(QrCodes.errorCorrection(image)).isEqualTo("M");
  }

  /** Bad prints stay readable (047 SC-002). */
  @Test
  @DisplayName("047: lesbar in Schwarzweiß mit 150 dpi, unscharf, gedreht und auf 71 % verkleinert")
  void checkCodeSurvivesPrintAndScan() throws Exception {
    byte[] pdf = builder.create(input(content(positions(), "")));
    java.awt.image.BufferedImage scan = QrCodes.render(pdf, 1, 150);

    assertThat(QrCodes.read(QrCodes.blackAndWhite(scan))).isEqualTo(CHECK_LINK);
    assertThat(QrCodes.read(QrCodes.blurred(scan))).isEqualTo(CHECK_LINK);
    assertThat(QrCodes.read(QrCodes.rotated(scan, 4))).isEqualTo(CHECK_LINK);
    assertThat(QrCodes.read(QrCodes.scaled(scan, 0.71))).isEqualTo(CHECK_LINK);
  }

  /** The longest numbers and a long address still fit and stay readable. */
  @Test
  @DisplayName("047: lange Adresse und größte Nummern bleiben lesbar")
  void longestCheckLink() throws Exception {
    String link =
        "https://versicherungsscheine.sehr-langer-vereinsname.example.org/pruefung#999999999.99999."
            + "F".repeat(32);

    byte[] pdf = builder.create(withCheckLink(input(content(positions(), "")), link));

    assertThat(QrCodes.read(QrCodes.blackAndWhite(QrCodes.render(pdf, 1, 200)))).isEqualTo(link);
  }

  /** The sample shows where the code stands, but it is no check code (047 FR-005). */
  @Test
  @DisplayName("047: Probedokument mit einem QR-Code, der kein Prüfcode ist")
  void sampleCheckCode() throws Exception {
    byte[] pdf =
        builder.sample("Beispielverein", input(content(positions(), "")).letterhead(), null);

    assertThat(QrCodes.read(pdf, 1)).startsWith("PROBEDOKUMENT").doesNotContain("#", "http");
    assertThat(QrCodes.read(pdf, 2)).isEqualTo(QrCodes.read(pdf, 1));
  }

  /**
   * The input with another text of the QR code.
   *
   * @param input the input
   * @param link the text
   * @return the changed input
   */
  private static DocumentInput withCheckLink(DocumentInput input, String link) {
    return new DocumentInput(
        input.organisationName(),
        input.letterhead(),
        input.logo(),
        input.mandateNumber(),
        input.versionNumber(),
        input.kind(),
        input.validFrom(),
        input.closedAt(),
        input.content(),
        input.totalSumNew(),
        input.totalSumPrevious(),
        input.trustedPerson(),
        input.bankName(),
        input.bic(),
        input.tractorLimit(),
        link);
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
    return input(content, new TrustedPersonLine("Erika Vertrauen", "09123 777", null, null));
  }

  /**
   * The input with an invented letterhead, association and trusted person.
   *
   * @param content the content
   * @param trustedPerson the trusted person (023 FR-003)
   * @return the input
   */
  private static DocumentInput input(MandateContent content, TrustedPersonLine trustedPerson) {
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
        null,
        10042,
        1,
        VersionKind.NEW,
        LocalDate.of(2026, 1, 1),
        CLOSED,
        content,
        content.insuredSums().total(),
        ZERO,
        trustedPerson,
        "Beispielbank",
        "COBADEFFXXX",
        new BigDecimal("50000"),
        CHECK_LINK);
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
                "Huber GbR",
                "Hans",
                "Huber",
                new MandateContent.Contact("089 1", null, "hof@example.org")),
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

  // ---------------------------------------------------------------- logo (022)

  /** Width of the page margin of the head in points (InsuranceDocument.SIDE). */
  private static final float SIDE = 42f;

  /** 40 mm and 25 mm in points (022 FR-004). */
  private static final float MAX_WIDTH = 40 * 72f / 25.4f;

  /** 25 mm in points. */
  private static final float MAX_HEIGHT = 25 * 72f / 25.4f;

  /** Lowest point of the head: page height minus top distance and height of the head. */
  private static final float HEAD_BOTTOM = 841.9f - 30f - 78f;

  /**
   * A PNG logo stands at the top left of every page, fitted into 40 × 25 mm without distortion; the
   * text of the head moves to the right (022 FR-004).
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Logo (PNG) im Kopf jeder Seite links, höchstens 40 × 25 mm, Text rückt nach rechts")
  void pngLogoInHead() throws Exception {
    LogoImage logo = logo(LogoImage.Type.PNG, pngBytes(300, 120), 300, 120);
    byte[] pdf = builder.create(withLogo(input(content(positions(), "")), logo));

    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
      for (int page = 0; page < document.getNumberOfPages(); page++) {
        List<Placed> placed = logos(document, page);
        assertThat(placed).hasSize(1);
        Placed image = placed.getFirst();
        assertThat(image.form()).isFalse();
        assertThat(image.width()).isCloseTo(MAX_WIDTH, org.assertj.core.data.Offset.offset(0.5f));
        assertThat(image.height())
            .isCloseTo(MAX_WIDTH * 120 / 300, org.assertj.core.data.Offset.offset(0.5f));
        assertThat(image.x()).isCloseTo(SIDE, org.assertj.core.data.Offset.offset(0.5f));
      }
      assertThat(firstX(document, 1, "Beispielverein")).isGreaterThan(SIDE + MAX_WIDTH);
    }
  }

  /**
   * An SVG logo is drawn as vector form, not embedded as file; a high logo is limited to 25 mm (022
   * FR-004, FR-010).
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Logo (SVG) als Zeichnung ohne eingebettete Datei, hohes Logo höchstens 25 mm")
  void svgLogoAsDrawing() throws Exception {
    byte[] svg =
        ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"200\">"
                + "<rect width=\"100\" height=\"200\" fill=\"#1a5f8a\"/></svg>")
            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
    byte[] pdf =
        builder.create(
            withLogo(input(content(positions(), "")), logo(LogoImage.Type.SVG, svg, 100, 200)));

    try (PDDocument document = Loader.loadPDF(pdf)) {
      List<Placed> placed = logos(document, 0);
      assertThat(placed).hasSize(1);
      assertThat(placed.getFirst().form()).isTrue();
      assertThat(placed.getFirst().height())
          .isCloseTo(MAX_HEIGHT, org.assertj.core.data.Offset.offset(0.5f));
      assertThat(placed.getFirst().width())
          .isCloseTo(MAX_HEIGHT / 2, org.assertj.core.data.Offset.offset(0.5f));
      assertThat(document.getDocumentCatalog().getNames()).isNull();
      assertThat(new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1))
          .doesNotContain("/EmbeddedFile")
          .doesNotContain("/JavaScript");
    }
  }

  /**
   * Without logo the head has no image and the name starts at the margin (022 SC-005).
   *
   * @throws Exception if the PDF cannot be read
   */
  @Test
  @DisplayName("Ohne Logo: kein Bild im Kopf, Name am Rand wie bisher")
  void withoutLogo() throws Exception {
    byte[] pdf = builder.create(input(content(positions(), "")));

    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(logos(document, 0)).isEmpty();
      assertThat(firstX(document, 1, "Beispielverein"))
          .isCloseTo(SIDE, org.assertj.core.data.Offset.offset(1f));
    }
  }

  /** A logo that cannot be drawn is reported, so that closing can leave it out (022 FR-010). */
  @Test
  @DisplayName("Nicht zeichenbares Logo wird gemeldet")
  void logoNotDrawable() {
    LogoImage broken =
        logo(
            LogoImage.Type.SVG,
            "kein svg".getBytes(java.nio.charset.StandardCharsets.UTF_8),
            100,
            100);

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> builder.create(withLogo(input(content(positions(), "")), broken)))
        .isInstanceOf(LogoNotDrawableException.class);
  }

  /**
   * The logo narrows the head: a long name that fits without logo overflows next to a wide logo,
   * despite the closer lines (022 FR-004, FR-005).
   */
  @Test
  @DisplayName("Mit breitem Logo wird ein Kopf zu lang, der ohne Logo passt")
  void logoNarrowsHead() {
    LetterheadValues letterhead = input(content(positions(), "")).letterhead();
    LogoImage wide = logo(LogoImage.Type.PNG, pngBytes(400, 100), 400, 100);
    boolean found = false;
    for (int words = 1; words <= 60 && !found; words++) {
      String name = String.join(" ", java.util.Collections.nCopies(words, "Beispielverein"));
      found = fits(name, letterhead, null) && !fits(name, letterhead, wide);
    }
    assertThat(found).isTrue();
  }

  /**
   * Whether the head fits.
   *
   * @param name the name of the association
   * @param letterhead the letterhead
   * @param logo the logo, or {@code null}
   * @return {@code true} if the sample can be created
   */
  private boolean fits(String name, LetterheadValues letterhead, @Nullable LogoImage logo) {
    try {
      builder.sample(name, letterhead, logo);
      return true;
    } catch (de.vera.next.organisation.LetterheadTooLongException tooLong) {
      return false;
    }
  }

  /**
   * The input with a logo.
   *
   * @param input the input
   * @param logo the logo
   * @return the input with the logo
   */
  private static DocumentInput withLogo(DocumentInput input, LogoImage logo) {
    return new DocumentInput(
        input.organisationName(),
        input.letterhead(),
        logo,
        input.mandateNumber(),
        input.versionNumber(),
        input.kind(),
        input.validFrom(),
        input.closedAt(),
        input.content(),
        input.totalSumNew(),
        input.totalSumPrevious(),
        input.trustedPerson(),
        input.bankName(),
        input.bic(),
        input.tractorLimit(),
        input.checkLink());
  }

  /**
   * A logo for the tests.
   *
   * @param type the type
   * @param content the bytes
   * @param width the width
   * @param height the height
   * @return the logo
   */
  private static LogoImage logo(LogoImage.Type type, byte[] content, int width, int height) {
    return new LogoImage(type, content, width, height, "0".repeat(64));
  }

  /**
   * A PNG of the given size.
   *
   * @param width the width
   * @param height the height
   * @return the PNG
   */
  private static byte[] pngBytes(int width, int height) {
    java.awt.image.BufferedImage image =
        new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    try {
      javax.imageio.ImageIO.write(image, "png", out);
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
    return out.toByteArray();
  }

  /**
   * An image or form drawn on a page.
   *
   * @param form whether it is a form (vector drawing) instead of an image
   * @param x the left edge in points
   * @param y the lower edge in points
   * @param width the width in points
   * @param height the height in points
   */
  private record Placed(boolean form, float x, float y, float width, float height) {}

  /**
   * What is drawn on a page besides the QR code at the right edge (047).
   *
   * @param document the document
   * @param page the page, from 0
   * @return the drawn objects
   * @throws java.io.IOException if the page cannot be read
   */
  private static List<Placed> logos(PDDocument document, int page) throws java.io.IOException {
    return placed(document, page).stream()
        .filter(drawn -> drawn.x() < PDRectangle.A4.getWidth() / 2)
        .toList();
  }

  /**
   * The images and forms drawn directly on a page.
   *
   * @param document the document
   * @param page the page, from 0
   * @return the drawn objects
   * @throws java.io.IOException if the page cannot be read
   */
  private static List<Placed> placed(PDDocument document, int page) throws java.io.IOException {
    List<Placed> found = new java.util.ArrayList<>();
    org.apache.pdfbox.contentstream.PDFStreamEngine engine =
        new org.apache.pdfbox.contentstream.PDFStreamEngine() {
          private int depth;

          {
            addOperator(new org.apache.pdfbox.contentstream.operator.state.Concatenate(this));
            addOperator(new org.apache.pdfbox.contentstream.operator.state.Save(this));
            addOperator(new org.apache.pdfbox.contentstream.operator.state.Restore(this));
            addOperator(new org.apache.pdfbox.contentstream.operator.DrawObject(this));
          }

          @Override
          protected void processOperator(
              org.apache.pdfbox.contentstream.operator.Operator operator,
              List<org.apache.pdfbox.cos.COSBase> operands)
              throws java.io.IOException {
            if ("Do".equals(operator.getName()) && depth == 0) {
              org.apache.pdfbox.pdmodel.graphics.PDXObject object =
                  getResources().getXObject((org.apache.pdfbox.cos.COSName) operands.getFirst());
              org.apache.pdfbox.util.Matrix ctm =
                  getGraphicsState().getCurrentTransformationMatrix();
              if (object
                  instanceof org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject formObject) {
                PDRectangle box = formObject.getBBox();
                found.add(
                    new Placed(
                        true,
                        ctm.getTranslateX(),
                        ctm.getTranslateY(),
                        box.getWidth() * ctm.getScalingFactorX(),
                        box.getHeight() * ctm.getScalingFactorY()));
              } else {
                found.add(
                    new Placed(
                        false,
                        ctm.getTranslateX(),
                        ctm.getTranslateY(),
                        ctm.getScalingFactorX(),
                        ctm.getScalingFactorY()));
              }
              depth++;
              try {
                super.processOperator(operator, operands);
              } finally {
                depth--;
              }
              return;
            }
            super.processOperator(operator, operands);
          }
        };
    engine.processPage(document.getPage(page));
    // Only the head; the page count of the footer is a form, too.
    return found.stream().filter(object -> object.y() > HEAD_BOTTOM).toList();
  }

  /**
   * The left edge of the first occurrence of a text on a page.
   *
   * @param document the document
   * @param page the page, from 1
   * @param text the text
   * @return the x position in points
   * @throws java.io.IOException if the page cannot be read
   */
  private static float firstX(PDDocument document, int page, String text)
      throws java.io.IOException {
    float[] x = {-1};
    PDFTextStripper stripper =
        new PDFTextStripper() {
          @Override
          protected void writeString(
              String string, List<org.apache.pdfbox.text.TextPosition> positions)
              throws java.io.IOException {
            int at = string.indexOf(text);
            if (x[0] < 0 && at >= 0) {
              x[0] = positions.get(at).getXDirAdj();
            }
            super.writeString(string, positions);
          }
        };
    stripper.setStartPage(page);
    stripper.setEndPage(page);
    stripper.getText(document);
    return x[0];
  }
}
