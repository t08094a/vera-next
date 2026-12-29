package de.vera.next.annex.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.organisation.LogoImage;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.assertj.core.data.Offset;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The product information sheet in the layout of Implementing Regulation (EU) 2017/1469 (043 FR-001
 * to FR-008, plan T-S3 to T-S5). Read back and rendered with PDFBox.
 */
class SheetDocumentTest {

  private static final String EDITION = "Fassung 2 vom 28.12.2026";

  /** The headings of the regulation in its order (FR-001). */
  private static final List<String> HEADINGS =
      List.of(
          "Um welche Art von Versicherung handelt es sich?",
          "Was ist versichert?",
          "Was ist nicht versichert?",
          "Gibt es Deckungsbeschränkungen?",
          "Wo bin ich versichert?",
          "Welche Verpflichtungen habe ich?",
          "Wann und wie zahle ich?",
          "Wann beginnt und endet die Deckung?",
          "Wie kann ich den Vertrag kündigen?");

  /** Resolution of the rendered pages in dots per point. */
  private static final int SCALE = 2;

  /** Smallest height of a small x: 1.2 mm in points. */
  private static final double MIN_X_HEIGHT = 1.2 * 72 / 25.4;

  /** Height of the small x of Helvetica as a part of the font size. */
  private static final double X_HEIGHT = 0.523;

  private final SheetDocument document = new SheetDocument();

  /** Title, head, notice and the nine headings appear in the given order (Art. 1, 2, 4, 6). */
  @Test
  @DisplayName("Titel, Kopf, Hinweis und neun Überschriften in der Reihenfolge der Verordnung")
  void order() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), "AB 12-3")) {
      List<String> expected =
          new ArrayList<>(
              List.of(
                  "Informationsblatt zu Versicherungsprodukten",
                  "Unternehmen: Musterverein VVaG, Sitz Musterstadt, Deutschland",
                  "Kleinerer Verein nach § 210 VAG",
                  "Aufsichtsbehörde: Musteraufsicht, Aufsichtsplatz 1, 12345 Musterstadt",
                  "Zulassungsnummer: AB 12-3",
                  "Produkt: Musterversicherung",
                  "Dieses Blatt gibt nur einen Überblick."));
      expected.addAll(HEADINGS);
      assertThat(text(pdf)).containsSubsequence(expected);
      assertThat(pdf.getNumberOfPages()).isEqualTo(1);
    }
  }

  /** Without licence number the line is missing completely (US3). */
  @Test
  @DisplayName("ohne Zulassungsnummer keine Zeile und kein Platzhalter")
  void withoutLicence() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), null)) {
      assertThat(text(pdf)).doesNotContain("Zulassungsnummer", "null");
    }
  }

  /** A4 portrait without anything active, whatever the texts say (FR-008, T-S3). */
  @Test
  @DisplayName("DIN A4 hochkant, keine aktiven Inhalte, Adressen und HTML nur als Text")
  void passive() throws IOException {
    ProductSheet sheet =
        SampleSheets.with(SheetField.TERM, "https://example.org <script>x</script> [a](b)");
    try (PDDocument pdf = create(sheet, null)) {
      assertThat(text(pdf)).contains("https://example.org <script>x</script> [a](b)");
      assertThat(pdf.getDocumentInformation().getTitle())
          .isEqualTo("Informationsblatt zu Versicherungsprodukten");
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

  /** Covered left, not covered and restrictions right, everything else over the width (FR-002). */
  @Test
  @DisplayName("Versichert links, nicht versichert und Beschränkungen rechts, Rest volle Breite")
  void columns() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), null)) {
      List<Line> lines = lines(pdf);
      Line type = line(lines, HEADINGS.get(0));
      Line insured = line(lines, HEADINGS.get(1));
      Line notInsured = line(lines, HEADINGS.get(2));
      Line restrictions = line(lines, HEADINGS.get(3));
      Line area = line(lines, HEADINGS.get(4));

      assertThat(insured.y()).isGreaterThan(type.y()).isEqualTo(notInsured.y());
      assertThat(insured.x()).isLessThan(150);
      assertThat(notInsured.x()).isGreaterThan(297);
      assertThat(restrictions.x()).isEqualTo(notInsured.x());
      assertThat(restrictions.y()).isGreaterThan(notInsured.y());
      assertThat(area.x()).isEqualTo(insured.x());
      assertThat(area.y())
          .isGreaterThan(line(lines, "Selbstbehalt 100 €").y())
          .isGreaterThan(line(lines, "Glasbruch").y());
    }
  }

  /** Every section but the first has its icon in its colour, left of the heading (FR-004). */
  @Test
  @DisplayName("Bildzeichen: Farbe je Abschnitt, weißes Zeichen, erster Abschnitt ohne")
  void icons() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), null)) {
      List<Line> lines = lines(pdf);
      BufferedImage page = render(pdf, 0);
      List<String> hues =
          List.of("green", "red", "orange", "blue", "green", "yellow", "blue", "black");
      for (int i = 0; i < hues.size(); i++) {
        String expected = hues.get(i);
        Line heading = line(lines, HEADINGS.get(i + 1));
        assertThat(hues(page, heading.x() - 26, heading.y() - 14, 24, 20))
            .as(heading.text())
            .contains(expected, "white")
            .doesNotContainAnyElementsOf(
                hues.stream().filter(hue -> !hue.equals(expected)).toList());
      }
      Line first = line(lines, HEADINGS.getFirst());
      assertThat(first.x()).isLessThan(line(lines, HEADINGS.get(1)).x());
      assertThat(hues(page, first.x() - 26, first.y() - 14, 24, 20)).containsOnly("white");
    }
  }

  /** The signs before the items; an optional cover has none of them (FR-005, Art. 4 and 6). */
  @Test
  @DisplayName("Zeichen vor den Punkten; Zusatzleistung mit neutralem Punkt")
  void signs() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), null)) {
      List<Line> lines = lines(pdf);
      BufferedImage page = render(pdf, 0);
      Map<String, String> expected =
          Map.of(
              "Sturm", "green",
              "Vorsatz", "red",
              "Selbstbehalt 100 €", "orange",
              "In Musterland", "blue");
      expected.forEach((item, hue) -> {
        Line line = line(lines, item);
        assertThat(hues(page, line.x() - 11, line.y() - 9, 10, 11))
            .as(item)
            .containsExactlyInAnyOrder(hue, "white");
      });
      for (String neutral : List.of("Glasbruch", "Schäden melden")) {
        Line line = line(lines, neutral);
        assertThat(hues(page, line.x() - 11, line.y() - 9, 10, 11))
            .as(neutral)
            .contains("black")
            .doesNotContain("green", "red", "orange", "blue");
      }
    }
  }

  /** The signs differ without colour, too: each covers another area (FR-006). */
  @Test
  @DisplayName("Häkchen, X und Ausrufezeichen unterscheiden sich ohne Farbe")
  void signsWithoutColour() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), null)) {
      List<Line> lines = lines(pdf);
      BufferedImage page = render(pdf, 0);
      List<String> shapes = new ArrayList<>();
      for (String item : List.of("Sturm", "Vorsatz", "Selbstbehalt 100 €")) {
        Line line = line(lines, item);
        shapes.add(shape(page, line.x() - 11, line.y() - 9, 10, 11));
      }
      assertThat(shapes).doesNotHaveDuplicates();
    }
  }

  /** No text is smaller than the regulation allows (FR-006, Art. 4). */
  @Test
  @DisplayName("x-Höhe überall mindestens 1,2 mm")
  void fontSize() throws IOException {
    try (PDDocument pdf = create(SampleSheets.sheet(), "1")) {
      assertThat(lines(pdf)).allMatch(line -> line.size() * X_HEIGHT >= MIN_X_HEIGHT);
    }
  }

  /** Edition and page number are on every page, nothing about a member (FR-007). */
  @Test
  @DisplayName("Fuß mit Fassung und Seitenzahl auf jeder Seite, auch bei Ende am Seitenrand")
  void footer() throws IOException {
    for (int count = 20; count <= 130; count += 3) {
      ProductSheet sheet =
          SampleSheets.with(SheetField.CANCELLATION, "Zeile\n".repeat(count) + "x");
      try (PDDocument pdf = create(sheet, null)) {
        int pages = pdf.getNumberOfPages();
        for (int page = 1; page <= pages; page++) {
          assertThat(text(pdf, page))
              .as("%d lines, page %d", count, page)
              .contains(EDITION, "Seite " + page + " von " + pages);
        }
        assertThat(text(pdf, 1)).doesNotContain("Mandatsnummer", "Mitglied");
      }
    }
  }

  /** A heading always has text below it on its page (Edge Cases). */
  @Test
  @DisplayName("Überschrift steht nie allein am Seitenende")
  void headingsKeepText() throws IOException {
    for (int count = 1; count <= 60; count++) {
      Map<SheetField, String> fields = SampleSheets.fields();
      fields.put(SheetField.TYPE, "Zeile\n".repeat(count) + "x");
      fields.put(SheetField.TERM, "# Zwischenüberschrift\nLetzter Text");
      try (PDDocument pdf = create(new ProductSheet(fields), null)) {
        List<Line> lines = lines(pdf);
        List<String> headings = new ArrayList<>(HEADINGS);
        headings.addAll(List.of("Gefahren", "Zusätzlich möglich", "Zwischenüberschrift"));
        for (String text : headings) {
          Line heading = line(lines, text);
          assertThat(lines)
              .as("%s after %d lines", text, count)
              .anyMatch(below ->
                  below.page() == heading.page()
                      && below.y() > heading.y()
                      && below.y() < heading.y() + 50
                      && !headings.contains(below.text())
                      && !below.text().startsWith(EDITION));
        }
      }
    }
  }

  /** Both columns run on for themselves; what follows starts below the longer one (Edge Cases). */
  @Test
  @DisplayName("Spalten laufen unabhängig über Seiten, danach geht es unter der längeren weiter")
  void columnsAcrossPages() throws IOException {
    String many = "- Punkt\n".repeat(60) + "- Schluss";
    for (SheetField longer : List.of(SheetField.INSURED, SheetField.RESTRICTIONS)) {
      try (PDDocument pdf = create(SampleSheets.with(longer, many), null)) {
        List<Line> lines = lines(pdf);
        Line last = line(lines, "Schluss");
        Line area = line(lines, "Wo bin ich versichert?");
        assertThat(last.page()).isEqualTo(2);
        assertThat(area.page()).isEqualTo(2);
        assertThat(area.y()).isGreaterThan(last.y());
        assertThat(lines.stream().filter(line -> line.text().equals("Punkt"))).hasSize(60);
      }
    }
  }

  /** Words wider than a column break; nothing leaves its column or the page (Edge Cases). */
  @Test
  @DisplayName("lange Wörter werden umbrochen, nichts ragt aus Spalte oder Seite")
  void longWords() throws IOException {
    Map<SheetField, String> fields = SampleSheets.fields();
    fields.put(SheetField.COMPANY, "W".repeat(200));
    fields.put(SheetField.NOTICE, "W".repeat(500));
    fields.put(SheetField.INSURED, "# " + "Ü".repeat(200) + "\n- " + "W".repeat(300));
    fields.put(SheetField.NOT_INSURED, "- " + "M".repeat(300));
    fields.put(SheetField.TERM, "W".repeat(300));
    try (PDDocument pdf = create(new ProductSheet(fields), "W".repeat(60))) {
      List<Line> lines = lines(pdf);
      assertThat(lines).allMatch(line -> line.x() >= 35 && line.right() <= 560);
      assertThat(lines.stream().filter(line -> line.text().matches("Ü+")))
          .isNotEmpty()
          .allMatch(line -> line.right() < 297);
      // Seven headings begin with a W, too.
      assertThat(count(lines, 'W')).isEqualTo(200 + 500 + 300 + 300 + 60 + 7);
      assertThat(count(lines, 'M')).isGreaterThanOrEqualTo(300);
    }
  }

  /** The logo stands right of the title and never changes the layout (FR-003, research R6). */
  @Test
  @DisplayName("Logo rechts neben dem Titel; Zeilen und Seiten wie ohne Logo")
  void logo() throws IOException {
    for (LogoImage logo :
        List.of(png(400, 50), png(50, 400), svg("<rect width='60' height='60' fill='#ff0000'/>"))) {
      try (PDDocument with = create(SampleSheets.sheet(), null, logo);
          PDDocument without = create(SampleSheets.sheet(), null)) {
        assertThat(lines(with)).isEqualTo(lines(without));
        assertThat(hues(render(with, 0), 460, 30, 100, 60)).contains("red");
        assertThat(hues(render(without, 0), 460, 30, 100, 60)).doesNotContain("red");
      }
    }
  }

  /** A logo that cannot be drawn is left out (Edge Cases). */
  @Test
  @DisplayName("nicht darstellbares Logo entfällt")
  void brokenLogo() throws IOException {
    LogoImage broken = new LogoImage(LogoImage.Type.PNG, new byte[] {1, 2}, 50, 50, "0".repeat(64));
    for (LogoImage logo :
        List.of(
            broken, new LogoImage(LogoImage.Type.SVG, new byte[] {1}, 50, 50, "0".repeat(64)))) {
      try (PDDocument pdf = create(SampleSheets.sheet(), null, logo)) {
        assertThat(text(pdf)).contains(HEADINGS);
      }
    }
  }

  /** An SVG never loads anything from outside (T-S5). */
  @Test
  @DisplayName("SVG lädt nichts von außen")
  void externalResource() throws IOException {
    java.nio.file.Path file = java.nio.file.Files.createTempFile("logo", ".png");
    try {
      java.nio.file.Files.write(file, png(60, 60).content());
      LogoImage logo = svg("<image width='60' height='60' href='" + file.toUri() + "'/>");
      try (PDDocument pdf = create(SampleSheets.sheet(), null, logo)) {
        assertThat(hues(render(pdf, 0), 460, 30, 100, 60)).doesNotContain("red");
      }
    } finally {
      java.nio.file.Files.delete(file);
    }
  }

  /** A text as long as a real sheet needs two pages (SC-002, research R4). */
  @Test
  @DisplayName("Blatt üblicher Länge hat zwei Seiten")
  void twoPages() {
    assertThat(document.pages(content(usual(), "W".repeat(60), null))).isEqualTo(2);
  }

  /** The number of pages is counted as printed (research R7). */
  @Test
  @DisplayName("gezählte Seiten entsprechen dem Dokument")
  void pages() throws IOException {
    for (int count : new int[] {1, 60, 120, 190}) {
      ProductSheet sheet = SampleSheets.with(SheetField.PAYMENT, "Zeile\n".repeat(count) + "x");
      try (PDDocument pdf = create(sheet, null)) {
        assertThat(document.pages(content(sheet, null, null))).isEqualTo(pdf.getNumberOfPages());
      }
    }
  }

  /** The largest sheet is ready in time (SC-004, T-S4). */
  @Test
  @DisplayName("größtes Blatt in höchstens 2 Sekunden")
  void largest() {
    Map<SheetField, String> fields = new EnumMap<>(SheetField.class);
    for (SheetField field : SheetField.values()) {
      fields.put(field, "- x" + "\n- x".repeat(field.maxLines() - 1));
    }
    fields.put(SheetField.INSURED, "- " + "ab ".repeat(1_600));
    ProductSheet sheet = new ProductSheet(fields);
    document.create(content(sheet, null, null));
    long start = System.nanoTime();
    document.create(content(sheet, null, null));
    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
  }

  /** Texts and licence number stay out of logs (T-S7). */
  @Test
  @DisplayName("toString nennt weder Text noch Zulassungsnummer")
  void safeToString() {
    assertThat(content(SampleSheets.sheet(), "AB 12", null).toString())
        .contains(EDITION)
        .doesNotContain("Muster", "AB 12");
  }

  /**
   * A line of text on a page; coordinates in points from the top left corner.
   *
   * @param page the number of the page, beginning with 1
   * @param x the left end
   * @param y the baseline
   * @param right the right end
   * @param size the size of the font
   * @param text the text
   */
  private record Line(int page, float x, float y, float right, float size, String text) {}

  /**
   * An invented sheet of the length of a real one: about 5,000 characters, mostly short items.
   *
   * @return the sheet
   */
  private static ProductSheet usual() {
    Map<SheetField, String> fields = SampleSheets.fields();
    String item = "\n- Ein erfundener Punkt, der so lang ist, dass er in der Spalte umbricht";
    fields.put(SheetField.NOTICE, "Ein Hinweis auf alle anderen Unterlagen. ".repeat(5).strip());
    fields.put(SheetField.TYPE, "Ein erfundener Satz über die Versicherung. ".repeat(7).strip());
    fields.put(SheetField.INSURED, ("# Gruppe" + item.repeat(6) + "\n\n").repeat(2) + "Ende");
    fields.put(SheetField.NOT_INSURED, item.repeat(7).strip());
    fields.put(SheetField.RESTRICTIONS, item.repeat(9).strip());
    fields.put(SheetField.AREA, item.repeat(5).strip());
    fields.put(SheetField.OBLIGATIONS, ("# Zeitraum" + item.repeat(4) + "\n").repeat(3).strip());
    for (SheetField field : List.of(SheetField.PAYMENT, SheetField.TERM, SheetField.CANCELLATION)) {
      fields.put(field, "Ein erfundener Satz über Fristen und Geld. ".repeat(11).strip());
    }
    return new ProductSheet(fields);
  }

  /**
   * Everything a sheet shows.
   *
   * @param sheet the texts
   * @param licence the licence number or {@code null}
   * @param logo the logo or {@code null}
   * @return the content
   */
  private static SheetContent content(
      ProductSheet sheet, @Nullable String licence, @Nullable LogoImage logo) {
    return new SheetContent(sheet, EDITION, licence, logo);
  }

  /**
   * Creates and reads a sheet without logo.
   *
   * @param sheet the texts
   * @param licence the licence number or {@code null}
   * @return the PDF
   * @throws IOException if it cannot be read
   */
  private PDDocument create(ProductSheet sheet, @Nullable String licence) throws IOException {
    return create(sheet, licence, null);
  }

  /**
   * Creates and reads a sheet.
   *
   * @param sheet the texts
   * @param licence the licence number or {@code null}
   * @param logo the logo or {@code null}
   * @return the PDF
   * @throws IOException if it cannot be read
   */
  private PDDocument create(ProductSheet sheet, @Nullable String licence, @Nullable LogoImage logo)
      throws IOException {
    return Loader.loadPDF(document.create(content(sheet, licence, logo)));
  }

  /**
   * The whole text.
   *
   * @param pdf the PDF
   * @return the text
   * @throws IOException if it cannot be read
   */
  private static String text(PDDocument pdf) throws IOException {
    return new PDFTextStripper().getText(pdf);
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

  /**
   * The lines of all pages with their places.
   *
   * @param pdf the PDF
   * @return the lines in the order of the content
   * @throws IOException if it cannot be read
   */
  private static List<Line> lines(PDDocument pdf) throws IOException {
    List<Line> lines = new ArrayList<>();
    PDFTextStripper stripper =
        new PDFTextStripper() {
          private final StringBuilder text = new StringBuilder();
          private final List<TextPosition> places = new ArrayList<>();

          @Override
          protected void writeString(String word, List<TextPosition> positions) {
            text.append(word);
            places.addAll(positions);
          }

          @Override
          protected void writeWordSeparator() {
            text.append(' ');
          }

          @Override
          protected void writeLineSeparator() {
            finishLine();
          }

          @Override
          protected void writePageEnd() {
            finishLine();
          }

          /* Adds the collected line. */
          private void finishLine() {
            if (!places.isEmpty()) {
              TextPosition first = places.getFirst();
              TextPosition last = places.getLast();
              lines.add(
                  new Line(
                      getCurrentPageNo(),
                      Math.round(first.getXDirAdj() * 10) / 10f,
                      Math.round(first.getYDirAdj() * 10) / 10f,
                      last.getXDirAdj() + last.getWidthDirAdj(),
                      first.getFontSizeInPt(),
                      text.toString().strip()));
            }
            text.setLength(0);
            places.clear();
          }
        };
    stripper.getText(pdf);
    return lines;
  }

  /**
   * The line with a text.
   *
   * @param lines the lines
   * @param text the whole text of the line
   * @return the line
   */
  private static Line line(List<Line> lines, String text) {
    return lines.stream()
        .filter(line -> line.text().equals(text))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no line " + text + " in " + lines));
  }

  /**
   * Counts a character.
   *
   * @param lines the lines
   * @param character the character
   * @return how often it appears
   */
  private static long count(List<Line> lines, char character) {
    return lines.stream()
        .flatMapToInt(line -> line.text().chars())
        .filter(c -> c == character)
        .count();
  }

  /**
   * Renders a page.
   *
   * @param pdf the PDF
   * @param page the page, from 0
   * @return the picture with {@value #SCALE} dots per point
   * @throws IOException if it cannot be rendered
   */
  private static BufferedImage render(PDDocument pdf, int page) throws IOException {
    return new PDFRenderer(pdf).renderImage(page, SCALE);
  }

  /**
   * The names of the clear colours in a part of a page; blurred edges do not count.
   *
   * @param page the picture
   * @param x left edge in points
   * @param y upper edge in points
   * @param width the width in points
   * @param height the height in points
   * @return the names, each once
   */
  private static List<String> hues(
      BufferedImage page, float x, float y, float width, float height) {
    int left = Math.max(0, Math.round(x * SCALE));
    int[] pixels =
        page.getRGB(
            left,
            Math.round(y * SCALE),
            Math.round(width * SCALE),
            Math.round(height * SCALE),
            null,
            0,
            Math.round(width * SCALE));
    return Arrays.stream(pixels)
        .mapToObj(SheetDocumentTest::hue)
        .filter(Objects::nonNull)
        .distinct()
        .toList();
  }

  /**
   * Names a colour.
   *
   * @param rgb the colour
   * @return the name, or {@code null} for a mixture
   */
  private static @Nullable String hue(int rgb) {
    Color color = new Color(rgb);
    float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
    int degrees = Math.round(hsb[0] * 360);
    if (hsb[1] < 0.05f) {
      return hsb[2] > 0.97f ? "white" : hsb[2] < 0.25f ? "black" : null;
    }
    if (hsb[1] < 0.6f) {
      return null;
    }
    if (degrees < 12 || degrees > 345) {
      return "red";
    }
    if (degrees >= 25 && degrees <= 38) {
      return "orange";
    }
    if (degrees >= 42 && degrees <= 60) {
      return "yellow";
    }
    if (degrees >= 90 && degrees <= 150) {
      return "green";
    }
    return degrees >= 200 && degrees <= 225 ? "blue" : "other";
  }

  /**
   * The black and white shape of a part of a page.
   *
   * @param page the picture
   * @param x left edge in points
   * @param y upper edge in points
   * @param width the width in points
   * @param height the height in points
   * @return one character per dot
   */
  private static String shape(BufferedImage page, float x, float y, int width, int height) {
    StringBuilder shape = new StringBuilder();
    for (int row = 0; row < height * SCALE; row++) {
      for (int column = 0; column < width * SCALE; column++) {
        Color color =
            new Color(page.getRGB(Math.round(x * SCALE) + column, Math.round(y * SCALE) + row));
        shape.append(color.getRed() + color.getGreen() + color.getBlue() < 600 ? 'x' : ' ');
      }
    }
    return shape.toString();
  }

  /**
   * A red PNG.
   *
   * @param width the width
   * @param height the height
   * @return the logo
   * @throws IOException if it cannot be written
   */
  private static LogoImage png(int width, int height) throws IOException {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    for (int x = 0; x < width; x++) {
      for (int y = 0; y < height; y++) {
        image.setRGB(x, y, Color.RED.getRGB());
      }
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(image, "png", out);
    return new LogoImage(LogoImage.Type.PNG, out.toByteArray(), width, height, "0".repeat(64));
  }

  /**
   * An SVG of 60 by 60 units.
   *
   * @param content its elements
   * @return the logo
   */
  private static LogoImage svg(String content) {
    String svg =
        "<svg xmlns='http://www.w3.org/2000/svg' width='60' height='60' viewBox='0 0 60 60'>"
            + content
            + "</svg>";
    return new LogoImage(
        LogoImage.Type.SVG,
        svg.getBytes(java.nio.charset.StandardCharsets.UTF_8),
        60,
        60,
        "0".repeat(64));
  }
}
