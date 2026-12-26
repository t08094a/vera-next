package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Check of uploaded PDF letters (030 tasks.md T018; spec FR-010, FR-012, SC-004; plan T-K2, T-K3).
 * All files are created here.
 */
class PdfLetterCheckTest {

  /** Unpacked size of the hostile streams: more than the memory of the tests. */
  private static final long BOMB = 2L * 1024 * 1024 * 1024;

  /**
   * A PDF with empty pages.
   *
   * @param pages the number of pages
   * @param change changes the catalog before saving
   * @param parameters whether objects are compressed
   * @return the bytes
   * @throws IOException if writing fails
   */
  private static byte[] pdf(
      int pages, Consumer<COSDictionary> change, CompressParameters parameters) throws IOException {
    try (PDDocument document = new PDDocument()) {
      for (int i = 0; i < pages; i++) {
        document.addPage(new PDPage());
      }
      change.accept(document.getDocumentCatalog().getCOSObject());
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out, parameters);
      return out.toByteArray();
    }
  }

  /**
   * A plain PDF as most scanners write it.
   *
   * @param pages the number of pages
   * @return the bytes
   * @throws IOException if writing fails
   */
  static byte[] pdf(int pages) throws IOException {
    return pdf(pages, catalog -> {}, CompressParameters.NO_COMPRESSION);
  }

  /**
   * A dictionary with one name.
   *
   * @param key the key
   * @param value the name
   * @return the dictionary
   */
  private static COSDictionary named(String key, String value) {
    COSDictionary dictionary = new COSDictionary();
    dictionary.setName(COSName.getPDFName(key), value);
    return dictionary;
  }

  /**
   * Sets a value of a dictionary.
   *
   * @param dictionary the dictionary
   * @param key the key
   * @param value the value
   * @return the dictionary
   */
  private static COSDictionary with(COSDictionary dictionary, String key, COSBase value) {
    dictionary.setItem(COSName.getPDFName(key), value);
    return dictionary;
  }

  /**
   * A handwritten file with a cross-reference table.
   *
   * @param trailer additional entries of the trailer
   * @param objects the objects from number 1 without frame
   * @return the bytes
   */
  private static byte[] handwritten(String trailer, List<byte[]> objects) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("%PDF-1.5\n"));
    StringBuilder table = new StringBuilder("0000000000 65535 f \n");
    for (int i = 0; i < objects.size(); i++) {
      table.append(String.format(java.util.Locale.ROOT, "%010d 00000 n \n", out.size()));
      out.writeBytes(ascii((i + 1) + " 0 obj\n"));
      out.writeBytes(objects.get(i));
      out.writeBytes(ascii("\nendobj\n"));
    }
    int start = out.size();
    int size = objects.size() + 1;
    out.writeBytes(ascii("xref\n0 " + size + "\n" + table));
    out.writeBytes(ascii("trailer\n<</Size " + size + "/Root 1 0 R" + trailer + ">>\n"));
    out.writeBytes(ascii("startxref\n" + start + "\n%%EOF\n"));
    return out.toByteArray();
  }

  /**
   * A handwritten file with one page and further objects.
   *
   * @param catalog additional entries of the catalog
   * @param more further objects from number 4
   * @return the bytes
   */
  private static byte[] onePage(String catalog, byte[]... more) {
    return handwritten(
        "",
        Stream.concat(
                Stream.of(
                    ascii("<</Type/Catalog/Pages 2 0 R" + catalog + ">>"),
                    ascii("<</Type/Pages/Kids[3 0 R]/Count 1>>"),
                    ascii("<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]>>")),
                Stream.of(more))
            .toList());
  }

  /**
   * A stream object that unpacks to spaces, after optional leading content.
   *
   * @param dictionary the entries without length
   * @param head the leading content
   * @param unpacked the number of spaces
   * @return the object
   * @throws IOException if packing fails
   */
  private static byte[] stream(String dictionary, String head, long unpacked) throws IOException {
    ByteArrayOutputStream packed = new ByteArrayOutputStream();
    Deflater fast = new Deflater(Deflater.BEST_SPEED);
    try (OutputStream out = new DeflaterOutputStream(packed, fast, 64 * 1024)) {
      out.write(ascii(head));
      byte[] block = " ".repeat(1024 * 1024).getBytes(StandardCharsets.US_ASCII);
      for (long written = 0; written < unpacked; written += block.length) {
        out.write(block);
      }
    } finally {
      fast.end();
    }
    ByteArrayOutputStream object = new ByteArrayOutputStream();
    object.writeBytes(ascii("<<" + dictionary + "/Length " + packed.size() + ">>\nstream\n"));
    object.writeBytes(packed.toByteArray());
    object.writeBytes(ascii("\nendstream"));
    return object.toByteArray();
  }

  /**
   * ASCII bytes.
   *
   * @param text the text
   * @return the bytes
   */
  private static byte[] ascii(String text) {
    return text.getBytes(StandardCharsets.US_ASCII);
  }

  /**
   * Expects a rejection.
   *
   * @param upload the bytes
   * @param code the reason
   */
  private static void assertRejected(byte[] upload, String code) {
    assertThatThrownBy(() -> PdfLetterCheck.require(upload))
        .isInstanceOfSatisfying(
            LetterRejectedException.class, rejected -> assertThat(rejected.code()).isEqualTo(code));
  }

  /**
   * Letters with 1 to 20 pages pass, with and without compressed objects, and stay unchanged.
   *
   * @param pages the number of pages
   * @throws IOException if writing fails
   */
  @ParameterizedTest
  @ValueSource(ints = {1, 20})
  @DisplayName("1 und 20 Seiten werden angenommen, die Bytes bleiben unverändert")
  void accepted(int pages) throws IOException {
    for (CompressParameters parameters :
        List.of(CompressParameters.NO_COMPRESSION, CompressParameters.DEFAULT_COMPRESSION)) {
      byte[] upload = pdf(pages, catalog -> {}, parameters);
      byte[] before = upload.clone();

      assertThatCode(() -> PdfLetterCheck.require(upload)).doesNotThrowAnyException();
      assertThat(upload).isEqualTo(before);
    }
  }

  /** The declared number of pages is not trusted. */
  @Test
  @DisplayName("0 und 21 Seiten werden abgewiesen, auch bei falsch angegebener Anzahl")
  void pages() throws IOException {
    assertRejected(pdf(0), "PAGES");
    assertRejected(pdf(21), "PAGES");
    byte[] lying =
        pdf(
            21,
            catalog -> catalog.getCOSDictionary(COSName.PAGES).setInt(COSName.COUNT, 1),
            CompressParameters.NO_COMPRESSION);
    assertRejected(lying, "PAGES");
  }

  /** What scanners and office programs set harmlessly passes. */
  @Test
  @DisplayName("Startansicht, Sprung im Dokument und Verweis auf eine Webseite sind erlaubt")
  void harmlessActions() throws IOException {
    COSArray view = new COSArray();
    view.add(COSName.getPDFName("Fit"));
    COSDictionary link = named("Subtype", "Link");
    COSDictionary uri = named("S", "URI");
    uri.setItem(COSName.getPDFName("URI"), new COSString("https://example.org/"));
    COSDictionary next = named("S", "GoTo");
    with(link, "A", with(uri, "Next", next));

    byte[] upload =
        pdf(
            1,
            catalog -> with(with(catalog, "OpenAction", view), "Beispiel", link),
            CompressParameters.NO_COMPRESSION);

    assertThatCode(() -> PdfLetterCheck.require(upload)).doesNotThrowAnyException();
  }

  /**
   * Active and embedded content in the catalog.
   *
   * @return a name and the change of the catalog
   */
  static Stream<Arguments> activeContent() {
    Map<String, Consumer<COSDictionary>> cases =
        Map.ofEntries(
            Map.entry(
                "Skript beim Öffnen",
                c ->
                    with(
                        c,
                        "OpenAction",
                        with(named("S", "JavaScript"), "JS", new COSString("app.alert(1)")))),
            Map.entry(
                "benannte Skripte",
                c ->
                    with(c, "Names", with(new COSDictionary(), "JavaScript", new COSDictionary()))),
            Map.entry("zusätzliche Aktionen", c -> with(c, "AA", new COSDictionary())),
            Map.entry("Programmstart", c -> with(c, "OpenAction", named("S", "Launch"))),
            Map.entry("unbekannte Aktion", c -> with(c, "OpenAction", named("S", "Neuartig"))),
            Map.entry("anderes Dokument", c -> with(c, "X", named("S", "GoToR"))),
            Map.entry("Formular senden", c -> with(c, "X", named("S", "SubmitForm"))),
            Map.entry("Webseite beim Öffnen", c -> with(c, "OpenAction", named("S", "URI"))),
            Map.entry("Drucken beim Öffnen", c -> with(c, "OpenAction", named("S", "Named"))),
            Map.entry(
                "Webseite nach dem Sprung beim Öffnen",
                c -> with(c, "OpenAction", with(named("S", "GoTo"), "Next", named("S", "URI")))),
            Map.entry(
                "Aktion nach erlaubter Aktion",
                c -> with(c, "OpenAction", with(named("S", "GoTo"), "Next", named("S", "Launch")))),
            Map.entry(
                "mehrere Folgeaktionen",
                c -> {
                  COSArray actions = new COSArray();
                  actions.add(named("S", "Neuartig"));
                  with(c, "OpenAction", with(named("S", "GoTo"), "Next", actions));
                }),
            Map.entry(
                "eingebettete Datei",
                c ->
                    with(
                        c,
                        "Names",
                        with(new COSDictionary(), "EmbeddedFiles", new COSDictionary()))),
            Map.entry(
                "Dateiangabe mit Inhalt",
                c -> with(c, "X", with(named("Type", "Filespec"), "EF", new COSDictionary()))),
            Map.entry(
                "XFA-Formular",
                c -> with(c, "AcroForm", with(new COSDictionary(), "XFA", new COSArray()))),
            Map.entry("RichMedia", c -> with(c, "X", named("Subtype", "RichMedia"))),
            Map.entry("Dateianhang", c -> with(c, "X", named("Subtype", "FileAttachment"))));
    return cases.entrySet().stream().map(e -> Arguments.of(e.getKey(), e.getValue()));
  }

  /**
   * Every kind of active content is found, also in compressed objects.
   *
   * @param name the kind
   * @param change adds it to the catalog
   * @throws IOException if writing fails
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("activeContent")
  @DisplayName("Skripte, Aktionen, eingebettete Dateien und Medien werden abgewiesen")
  void active(String name, Consumer<COSDictionary> change) throws IOException {
    assertRejected(pdf(1, change, CompressParameters.NO_COMPRESSION), "ACTIVE_CONTENT");
    assertRejected(pdf(1, change, CompressParameters.DEFAULT_COMPRESSION), "ACTIVE_CONTENT");
  }

  /** Hidden active content is found as well. */
  @Test
  @DisplayName("Skript in nicht verknüpftem Objekt und mit #xx geschrieben wird gefunden")
  void hidden() {
    byte[] unlinked = onePage("", ascii("<</S/JavaScript/JS(app.alert\\(1\\))>>"));
    byte[] escaped = onePage("/OpenAction<</S/#4aava#53cript/#4a#53(x)>>");
    byte[] indirect = onePage("/OpenAction 4 0 R", ascii("<</S 5 0 R>>"), ascii("/Launch"));

    assertThatCode(() -> PdfLetterCheck.require(onePage(""))).doesNotThrowAnyException();
    assertRejected(unlinked, "ACTIVE_CONTENT");
    assertRejected(escaped, "ACTIVE_CONTENT");
    assertRejected(indirect, "ACTIVE_CONTENT");
  }

  /**
   * An object PDFBox cannot read would otherwise be skipped without a word, although a tolerant
   * viewer may repair it and run its script.
   *
   * @throws IOException if packing fails
   */
  @Test
  @DisplayName("Objekte, die sich nicht lesen lassen, führen zur Ablehnung")
  void unreadableObjects() throws IOException {
    String script = "<</S/JavaScript/JS(app.alert)>>";
    byte[] packed = stream("/Type/ObjStm/N 1/First 4/Filter/FlateDecode", "9 0 " + script, 0);
    byte[] wrongChecksum = packed.clone();
    wrongChecksum[packed.length - "\nendstream".length() - 1] ^= 1;
    byte[] strayBracket = onePage("/OpenAction 4 0 R", ascii("<</S/JavaScript/JS(app.alert)]>>"));

    assertRejected(withObjectStream(packed), "ACTIVE_CONTENT");
    assertRejected(withObjectStream(wrongChecksum), "UNREADABLE");
    assertRejected(misplaced(onePage("/OpenAction 4 0 R", ascii(script))), "ACTIVE_CONTENT");
    assertThatThrownBy(() -> PdfLetterCheck.require(strayBracket))
        .isInstanceOf(LetterRejectedException.class);
  }

  /** An empty object is no damage, and one wrong position is repaired in plain files. */
  @Test
  @DisplayName("leere Objekte und eine falsche Position in einfachen Dateien werden angenommen")
  void harmlessDamage() {
    assertThatCode(() -> PdfLetterCheck.require(onePage("", ascii("null"))))
        .doesNotThrowAnyException();
    assertThatCode(() -> PdfLetterCheck.require(misplaced(onePage("", ascii("<</X 1>>")))))
        .doesNotThrowAnyException();
  }

  /**
   * Makes the table point to a wrong position for object 4.
   *
   * @param pdf a handwritten file
   * @return the damaged file
   */
  private static byte[] misplaced(byte[] pdf) {
    String text = new String(pdf, StandardCharsets.ISO_8859_1);
    String entry = String.format(java.util.Locale.ROOT, "%010d 00000 n", text.indexOf("4 0 obj"));
    assertThat(text).contains(entry);
    return text.replace(entry, "0000000011 00000 n").getBytes(StandardCharsets.ISO_8859_1);
  }

  /**
   * Protected files are rejected, even if they open without password.
   *
   * @param userPassword the password for opening
   * @throws IOException if writing fails
   */
  @ParameterizedTest
  @ValueSource(strings = {"geheim", ""})
  @DisplayName("Passwortschutz wird abgewiesen, auch nur mit Besitzerkennwort")
  void password(String userPassword) throws IOException {
    try (PDDocument document = new PDDocument()) {
      document.addPage(new PDPage());
      document.protect(
          new StandardProtectionPolicy("besitzer", userPassword, new AccessPermission()));
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      document.save(out);

      assertRejected(out.toByteArray(), "PASSWORD");
    }
  }

  /** Other and damaged files. */
  @Test
  @DisplayName("umbenannter Text, leere und abgeschnittene Datei werden abgewiesen")
  void notReadable() throws IOException {
    byte[] whole = pdf(3, catalog -> {}, CompressParameters.DEFAULT_COMPRESSION);

    assertRejected(new byte[0], "FORMAT");
    assertRejected(ascii("Sehr geehrte Damen und Herren"), "FORMAT");
    assertRejected(ascii("<html>%PDF-1.7</html>"), "FORMAT");
    assertRejected(ascii("%PDF-1.7\n"), "UNREADABLE");
    assertRejected(java.util.Arrays.copyOf(whole, whole.length / 3), "UNREADABLE");
  }

  /** Scanners sometimes write a wrong position of the table; without object streams this passes. */
  @Test
  @DisplayName("falsche Position der Objekttabelle wird bei einfachen Dateien toleriert")
  void repaired() throws IOException {
    String damaged =
        new String(pdf(2), StandardCharsets.ISO_8859_1)
            .replaceFirst("startxref\\s+\\d+", "startxref\n7");

    assertThatCode(() -> PdfLetterCheck.require(damaged.getBytes(StandardCharsets.ISO_8859_1)))
        .doesNotThrowAnyException();
  }

  /** The streams PDFBox unpacks while reading are limited (plan T-K3). */
  @Test
  @Timeout(60)
  @DisplayName("Ströme mit 2 GB entpackt werden abgewiesen, ohne den Speicher zu füllen")
  void bombs() throws IOException {
    byte[] table = stream("/Type/XRef/W[1 1 1]/Size 5/Filter/FlateDecode/Root 1 0 R", "", BOMB);
    byte[] objects = stream("/Type/ObjStm/N 1/First 4/Filter/FlateDecode", "9 0 <<>>", BOMB);

    assertRejected(withCrossReferenceStream(table), "UNREADABLE");
    assertRejected(withObjectStream(objects), "UNREADABLE");
    // The declared type is optional for reading, so its absence must not disable the limit.
    assertRejected(
        withObjectStream(stream("/N 1/First 4/Filter/FlateDecode", "9 0 <<>>", BOMB)),
        "UNREADABLE");
  }

  /** Filters that could multiply the size in several steps are not accepted for these streams. */
  @Test
  @DisplayName("andere und mehrere Filter an Objektströmen werden abgewiesen")
  void filters() throws IOException {
    for (String filter : List.of("/LZWDecode", "[/FlateDecode/FlateDecode]", "/ASCIIHexDecode")) {
      byte[] objects = stream("/Type/ObjStm/N 1/First 4/Filter" + filter, "9 0 <<>>", 1);
      assertRejected(withObjectStream(objects), "UNREADABLE");
    }
  }

  /** Too many and too deeply nested objects end the check without exhausting anything. */
  @Test
  @Timeout(60)
  @DisplayName("über 50.000 Objekte und tiefe Verschachtelung werden abgewiesen")
  void structure() {
    byte[][] many = new byte[PdfLetterCheck.MAX_OBJECTS][];
    java.util.Arrays.fill(many, ascii("null"));

    assertRejected(onePage("", many), "UNREADABLE");
    assertRejected(onePage("/X" + "[".repeat(100_000) + "]".repeat(100_000)), "UNREADABLE");
  }

  /** A page tree that refers to itself ends the check. */
  @Test
  @Timeout(60)
  @DisplayName("Seitenbaum mit Verweis auf sich selbst wird abgewiesen")
  void cyclicPages() {
    byte[] cyclic =
        handwritten(
            "",
            List.of(
                ascii("<</Type/Catalog/Pages 2 0 R>>"),
                ascii("<</Type/Pages/Kids[2 0 R 2 0 R]/Count 1>>")));

    assertThatThrownBy(() -> PdfLetterCheck.require(cyclic))
        .isInstanceOf(LetterRejectedException.class);
  }

  /**
   * A file whose cross-references are only a stream.
   *
   * @param table the stream object
   * @return the bytes
   */
  private static byte[] withCrossReferenceStream(byte[] table) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("%PDF-1.5\n1 0 obj\n<</Type/Catalog/Pages 2 0 R>>\nendobj\n"));
    out.writeBytes(ascii("2 0 obj\n<</Type/Pages/Kids[]/Count 0>>\nendobj\n"));
    int start = out.size();
    out.writeBytes(ascii("4 0 obj\n"));
    out.writeBytes(table);
    out.writeBytes(ascii("\nendobj\nstartxref\n" + start + "\n%%EOF\n"));
    return out.toByteArray();
  }

  /**
   * A file with cross-reference stream whose object 9 lies in object stream 4.
   *
   * @param objects the object stream
   * @return the bytes
   */
  private static byte[] withObjectStream(byte[] objects) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("%PDF-1.5\n"));
    List<byte[]> plain =
        List.of(
            ascii("<</Type/Catalog/Pages 2 0 R/X 9 0 R>>"),
            ascii("<</Type/Pages/Kids[3 0 R]/Count 1>>"),
            ascii("<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]>>"),
            objects);
    ByteArrayOutputStream table = new ByteArrayOutputStream();
    entry(table, 0, 0);
    for (int i = 0; i < plain.size(); i++) {
      entry(table, 1, out.size());
      out.writeBytes(ascii((i + 1) + " 0 obj\n"));
      out.writeBytes(plain.get(i));
      out.writeBytes(ascii("\nendobj\n"));
    }
    entry(table, 1, out.size());
    entry(table, 0, 0);
    entry(table, 0, 0);
    entry(table, 0, 0);
    entry(table, 2, 4);
    int start = out.size();
    out.writeBytes(
        ascii(
            "5 0 obj\n<</Type/XRef/W[1 4 1]/Size 10/Root 1 0 R/Length "
                + table.size()
                + ">>\nstream\n"));
    out.writeBytes(table.toByteArray());
    out.writeBytes(ascii("\nendstream\nendobj\nstartxref\n" + start + "\n%%EOF\n"));
    return out.toByteArray();
  }

  /**
   * An entry of a cross-reference stream with widths 1, 4 and 1.
   *
   * @param table the table
   * @param type 0 free, 1 at an offset, 2 in an object stream
   * @param value offset or number of the object stream
   */
  private static void entry(ByteArrayOutputStream table, int type, int value) {
    table.write(type);
    table.writeBytes(java.nio.ByteBuffer.allocate(4).putInt(value).array());
    table.write(0);
  }
}
