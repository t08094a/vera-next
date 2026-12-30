package de.vera.next.export.internal;

import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.mandate.ExportedChange;
import de.vera.next.mandate.ExportedMandate;
import de.vera.next.mandate.ExportedVersion;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the entries of an export archive (005 contracts/export-format.md; FR-008 to FR-010;
 * research R3, R10): {@code export.json} as a stream, then {@code schema.json} and {@code
 * LIESMICH.txt}.
 *
 * <p>Mandates go straight into the encrypted archive. The history belongs after all mandates, so it
 * is buffered in a temporary file next to the archive, encrypted with a key that exists only in
 * memory (AES-CTR); the memory need does not grow with the number of mandates. The checksums follow
 * at the end of {@code export.json}, when they are known.
 */
final class ExportWriter implements AutoCloseable {

  /** Name of the data in the archive. */
  static final String DATA = "export.json";

  /** Name of the schema in the archive. */
  static final String SCHEMA = "schema.json";

  /** Name of the instructions in the archive. */
  static final String README = "LIESMICH.txt";

  private static final String SPOOL_CIPHER = "AES/CTR/NoPadding";

  /** Key length of the temporary file in bits. */
  private static final int SPOOL_KEY_BITS = 256;

  /** Length of the counter block of AES-CTR in bytes. */
  private static final int SPOOL_IV_BYTES = 16;

  private final EncryptedArchive archive;
  private final JsonMapper mapper;
  private final ExportKind kind;
  private final JsonGenerator data;
  private final Path spoolFile;
  private final SecretKey spoolKey;
  private final byte[] spoolIv;
  private final JsonGenerator spool;
  private int mandates;
  private int history;
  private BigDecimal insuredSumTotal = BigDecimal.ZERO.setScale(2);
  private boolean finished;

  /**
   * The header of {@code export.json}.
   *
   * @param kind the kind of export
   * @param createdAt the time of creation
   * @param scope the scope
   * @param trustedPerson user name of the trusted person of the scope, if any
   */
  record Header(
      ExportKind kind, Instant createdAt, ExportScope scope, @Nullable String trustedPerson) {}

  /**
   * The checksums of a finished export (FR-008).
   *
   * @param mandates number of mandates
   * @param history number of history entries
   * @param insuredSumTotal sum of the total insured sums, two decimals
   */
  record Counts(int mandates, int history, BigDecimal insuredSumTotal) {}

  /**
   * Opens the writer and writes the header.
   *
   * @param archive the encrypted archive, empty
   * @param spoolFile the temporary file of the history; must not exist
   * @param mapper the JSON mapper
   * @param header the header
   * @throws IOException if writing fails
   */
  ExportWriter(EncryptedArchive archive, Path spoolFile, JsonMapper mapper, Header header)
      throws IOException {
    this.archive = archive;
    this.mapper = mapper;
    this.kind = header.kind();
    this.spoolFile = spoolFile;
    try {
      KeyGenerator keys = KeyGenerator.getInstance("AES");
      keys.init(SPOOL_KEY_BITS);
      this.spoolKey = keys.generateKey();
      this.spoolIv = new byte[SPOOL_IV_BYTES];
      new SecureRandom().nextBytes(spoolIv);
      Cipher cipher = Cipher.getInstance(SPOOL_CIPHER);
      cipher.init(Cipher.ENCRYPT_MODE, spoolKey, new IvParameterSpec(spoolIv));
      OutputStream raw = ExportStore.create(spoolFile);
      this.spool =
          mapper.createGenerator(new CipherOutputStream(new BufferedOutputStream(raw), cipher));
    } catch (GeneralSecurityException failure) {
      throw new IOException("spool cipher not available", failure);
    }
    this.data = mapper.createGenerator(archive.entry(DATA));
    data.writeStartObject();
    data.writeStringProperty("format", ExportFormat.FORMAT);
    data.writeNumberProperty("version", ExportFormat.VERSION);
    data.writeStringProperty("art", ExportFormat.kindName(kind));
    data.writeStringProperty("erzeugtAm", header.createdAt().toString());
    writeScope(header);
    data.writeName("mandate");
    data.writeStartArray();
  }

  /**
   * The closed versions of the insurance certificate (020 FR-015; export-format.md: Version).
   *
   * @param mandate the mandate
   * @return one entry per version, oldest first
   */
  private static List<Map<String, Object>> versions(ExportedMandate mandate) {
    List<Map<String, Object>> versions = new java.util.ArrayList<>();
    for (ExportedVersion version : mandate.versions()) {
      Map<String, Object> entry = new LinkedHashMap<>();
      entry.put("nummer", version.number());
      entry.put("gueltigAb", version.validFrom().toString());
      entry.put("abgeschlossenAm", version.closedAt().toString());
      entry.put("art", ExportFormat.versionKind(version.kind()));
      entry.put("gesamtsummeNeu", version.totalSumNew());
      entry.put("gesamtsummeAlt", version.totalSumPrevious());
      Instant liftedAt = version.liftedAt();
      String liftedReason = version.liftedReason();
      if (liftedAt != null && liftedReason != null) {
        entry.put("aufgehobenAm", liftedAt.toString());
        entry.put("aufhebungsgrund", ExportFormat.liftedReason(liftedReason));
      }
      List<Map<String, Object>> summary = new java.util.ArrayList<>();
      for (ExportedVersion.Entry change : version.summary()) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("element", ExportFormat.versionElement(change.element()));
        putIfPresent(item, "id", change.id());
        item.put("aenderung", ExportFormat.versionChange(change.change()));
        putIfPresent(item, "bezeichnung", change.name());
        putIfPresent(item, "feld", change.field());
        putIfPresent(item, "alterWert", change.before());
        putIfPresent(item, "neuerWert", change.after());
        summary.add(item);
      }
      entry.put("zusammenfassung", summary);
      versions.add(entry);
    }
    return versions;
  }

  /**
   * Puts a value only if present.
   *
   * @param target the map
   * @param key the key
   * @param value the value, or {@code null}
   */
  private static void putIfPresent(Map<String, Object> target, String key, @Nullable String value) {
    if (value != null) {
      target.put(key, value);
    }
  }

  /**
   * Writes one mandate and buffers its history.
   *
   * @param mandate the mandate
   * @param ownerName user name of the responsible trusted person, only for a full export
   */
  void mandate(ExportedMandate mandate, @Nullable String ownerName) {
    Map<String, Object> tree = new LinkedHashMap<>();
    tree.put("mandatsnummer", mandate.mandateNumber());
    tree.put("status", ExportFormat.status(mandate.status()));
    tree.put("eingeschraenkt", mandate.restricted());
    tree.put("nichtPflichtigeAngabenGeloescht", mandate.reduced());
    if (kind == ExportKind.FULL && ownerName != null) {
      tree.put("zustaendig", ownerName);
    }
    Map<String, String> values = mandate.values();
    for (ExportFormat.Field field : ExportFormat.fields(kind)) {
      String raw = values.get(field.source());
      if (raw != null) {
        put(tree, field.name(), converted(field.type(), raw));
      }
    }
    List<Map<String, Object>> positions = ExportPositions.of(values, kind);
    if (!positions.isEmpty()) {
      tree.put("positionen", positions);
    }
    List<Map<String, Object>> buildings = ExportGroups.buildings(values);
    if (!buildings.isEmpty()) {
      tree.put("gebaeude", buildings);
    }
    List<Map<String, Object>> groups = ExportGroups.of(values, kind);
    if (!groups.isEmpty()) {
      tree.put("gruppen", groups);
    }
    if (kind == ExportKind.FULL && mandate.draft()) {
      tree.put("entwurf", true);
    }
    List<Map<String, Object>> versions = versions(mandate);
    if (!versions.isEmpty()) {
      tree.put("versionen", versions);
    }
    String total = values.get("insuredSums.total");
    if (total != null) {
      insuredSumTotal = insuredSumTotal.add(amount(total));
    }
    writeTree(data, tree);
    mandates++;
    for (ExportedChange change : mandate.history()) {
      ExportFormat.Field field = ExportFormat.historyField(change.field(), kind);
      if (field == null) {
        continue;
      }
      spool.writeStartObject();
      spool.writeNumberProperty("mandatsnummer", mandate.mandateNumber());
      spool.writeStringProperty("zeitpunkt", change.occurredAt().toString());
      spool.writeStringProperty("vorgang", ExportFormat.action(change.action()));
      spool.writeStringProperty("feld", field.name());
      String before = change.oldValue();
      if (before != null) {
        spool.writeStringProperty("alterWert", historyValue(field.type(), before));
      }
      String after = change.newValue();
      if (after != null) {
        spool.writeStringProperty("neuerWert", historyValue(field.type(), after));
      }
      spool.writeEndObject();
      history++;
    }
  }

  /**
   * Writes the history and the checksums, then {@code schema.json} and {@code LIESMICH.txt}.
   *
   * @return the checksums
   * @throws IOException if writing fails
   */
  Counts finish() throws IOException {
    data.writeEndArray();
    spool.close();
    data.writeName("verlauf");
    data.writeStartArray();
    try (InputStream in = spoolInput();
        JsonParser parser = mapper.createParser(in)) {
      while (parser.nextToken() == JsonToken.START_OBJECT) {
        data.copyCurrentStructure(parser);
      }
    }
    data.writeEndArray();
    data.writeName("kontrollsummen");
    data.writeStartObject();
    data.writeNumberProperty("mandate", mandates);
    data.writeNumberProperty("verlauf", history);
    data.writeStringProperty("summeVersicherungssummen", insuredSumTotal.toPlainString());
    data.writeEndObject();
    data.writeEndObject();
    data.close();
    try (OutputStream schema = archive.entry(SCHEMA)) {
      mapper
          .writerWithDefaultPrettyPrinter()
          .writeValue(new NonClosing(schema), ExportFormat.schema(mapper, kind));
    }
    try (OutputStream readme = archive.entry(README)) {
      readme.write(readme().getBytes(StandardCharsets.UTF_8));
    }
    finished = true;
    return new Counts(mandates, history, insuredSumTotal);
  }

  /**
   * Closes the generators and deletes the temporary file of the history.
   *
   * @throws IOException if deleting fails
   */
  @Override
  public void close() throws IOException {
    try {
      if (!finished) {
        spool.close();
        data.close();
      }
    } finally {
      Files.deleteIfExists(spoolFile);
    }
  }

  /**
   * Writes the scope of the header.
   *
   * @param header the header
   */
  private void writeScope(Header header) {
    ExportScope scope = header.scope();
    data.writeName("umfang");
    data.writeStartObject();
    String type =
        switch (scope.type()) {
          case ALL -> "ALLE";
          case TRUSTED_PERSON -> "VERTRAUENSPERSON";
          case PERIOD -> "ZEITRAUM";
        };
    data.writeStringProperty("typ", type);
    String trustedPerson = header.trustedPerson();
    if (trustedPerson != null) {
      data.writeStringProperty("vertrauensperson", trustedPerson);
    }
    LocalDate from = scope.from();
    LocalDate to = scope.to();
    if (from != null && to != null) {
      data.writeStringProperty("von", from.toString());
      data.writeStringProperty("bis", to.toString());
    }
    data.writeEndObject();
  }

  /**
   * Opens the buffered history for reading.
   *
   * @return the decrypted stream
   * @throws IOException if the file cannot be read
   */
  private InputStream spoolInput() throws IOException {
    try {
      Cipher cipher = Cipher.getInstance(SPOOL_CIPHER);
      cipher.init(Cipher.DECRYPT_MODE, spoolKey, new IvParameterSpec(spoolIv));
      return new CipherInputStream(
          new BufferedInputStream(Files.newInputStream(spoolFile)), cipher);
    } catch (GeneralSecurityException failure) {
      throw new IOException("spool cipher not available", failure);
    }
  }

  /**
   * Converts a value of the mandate module to the type of the file.
   *
   * @param type the type
   * @param raw the value as text
   * @return text or boolean
   */
  private static Object converted(ExportFormat.Type type, String raw) {
    return switch (type) {
      case TEXT, DATE -> raw;
      case BOOLEAN -> Boolean.parseBoolean(raw);
      case AMOUNT -> amount(raw).toPlainString();
      case TERMINATION -> ExportFormat.termination(raw);
      case CHANGE_REASON -> ExportFormat.changeReason(raw);
      case TRANSFER_REASON -> ExportFormat.transferReason(raw);
    };
  }

  /**
   * Converts a value of the history to text in the format of the file; amounts with two decimals,
   * kinds of termination as constants, everything else unchanged.
   *
   * @param type the type of the field
   * @param raw the value as text
   * @return the value
   */
  private static String historyValue(ExportFormat.Type type, String raw) {
    try {
      return switch (type) {
        case AMOUNT -> amount(raw).toPlainString();
        case TERMINATION -> ExportFormat.termination(raw);
        case CHANGE_REASON -> ExportFormat.changeReason(raw);
        case TRANSFER_REASON -> ExportFormat.transferReason(raw);
        case TEXT, DATE, BOOLEAN -> raw;
      };
    } catch (ArithmeticException | IllegalArgumentException unexpected) {
      return raw;
    }
  }

  /**
   * Reads an amount with two decimals; more decimals would need rounding and are refused.
   *
   * @param raw the amount as text
   * @return the amount with scale 2
   */
  private static BigDecimal amount(String raw) {
    return new BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY);
  }

  /**
   * Puts a value into the tree under a name with groups separated by a point.
   *
   * @param tree the tree of the mandate
   * @param name the name
   * @param value the value
   */
  @SuppressWarnings("unchecked") // the tree holds maps for groups only
  private static void put(Map<String, Object> tree, String name, Object value) {
    int point = name.indexOf('.');
    if (point < 0) {
      tree.put(name, value);
      return;
    }
    Map<String, Object> group =
        (Map<String, Object>)
            tree.computeIfAbsent(
                name.substring(0, point), g -> new LinkedHashMap<String, Object>());
    group.put(name.substring(point + 1), value);
  }

  /**
   * Writes a tree of maps, texts, numbers and booleans.
   *
   * @param generator the generator
   * @param tree the tree
   */
  @SuppressWarnings("unchecked") // the tree holds maps for groups only
  private static void writeTree(JsonGenerator generator, Map<String, Object> tree) {
    generator.writeStartObject();
    for (Map.Entry<String, Object> entry : tree.entrySet()) {
      generator.writeName(entry.getKey());
      switch (entry.getValue()) {
        case Map<?, ?> group -> writeTree(generator, (Map<String, Object>) group);
        case List<?> items -> {
          generator.writeStartArray();
          for (Object item : items) {
            writeTree(generator, (Map<String, Object>) item);
          }
          generator.writeEndArray();
        }
        case Boolean flag -> generator.writeBoolean(flag);
        case Integer number -> generator.writeNumber(number);
        default -> generator.writeString(entry.getValue().toString());
      }
    }
    generator.writeEndObject();
  }

  /**
   * The instructions in the archive (research R4).
   *
   * @return the text
   */
  private String readme() {
    String name =
        kind == ExportKind.FULL
            ? "Vollexport für einen Systemwechsel"
            : "Export für die Finanzbehörde (§ 147 Abs. 6 AO)";
    return """
    VERA – %s
    ===========================================================

    Öffnen
    ------
    Das Archiv ist nach WinZip-AES mit AES-256 verschlüsselt. Es lässt sich mit 7-Zip,
    WinZip oder unzip ab Version 6 mit dem getrennt übergebenen Passwort öffnen
    (24 Zeichen, Großbuchstaben und Ziffern, ohne Leerzeichen). Der Windows-Explorer
    kann es nicht öffnen.

    Inhalt
    ------
    export.json   Die Daten: Kopf (format, version, art, erzeugtAm, umfang), die Liste
                  "mandate" (je Mandat ein Eintrag, nach Mandatsnummer), die Liste
                  "verlauf" (Änderungen nach Mandatsnummer und Zeitpunkt) und am Ende
                  "kontrollsummen".
    schema.json   Beschreibung jedes Feldes als JSON Schema (Draft 2020-12).
    LIESMICH.txt  Diese Datei.

    Formate
    -------
    Beträge als Text mit Punkt und zwei Nachkommastellen (z. B. "1234.50"), Datum als
    JJJJ-MM-TT, Zeitpunkte nach ISO 8601 in UTC (z. B. "2027-03-01T09:15:00Z"). Fehlt eine
    Angabe, weil sie nach Ablauf der Aufbewahrungsfrist gelöscht ist, fehlt das Feld.
    Jedes Mandat ergibt eine Zeile, jedes Feld (in Punktschreibweise, z. B.
    "anschrift.ort") eine Spalte.

    Prüfung der Vollständigkeit
    ---------------------------
    kontrollsummen.mandate   = Zahl der Einträge in "mandate"
    kontrollsummen.verlauf   = Zahl der Einträge in "verlauf"
    kontrollsummen.summeVersicherungssummen
                             = Summe von "versicherungssummen.gesamt" über alle Mandate
    Der Prüfwert (SHA-256) der Archivdatei steht in VERA beim Export und im Protokoll.
    """
        .formatted(name);
  }

  /** Lets a writer close the JSON without closing the entry; the caller closes it. */
  private static final class NonClosing extends java.io.FilterOutputStream {

    /**
     * Wraps a stream.
     *
     * @param out the stream
     */
    NonClosing(OutputStream out) {
      super(out);
    }

    /**
     * Writes a part of an array directly.
     *
     * @param bytes the bytes
     * @param offset the start
     * @param length the number
     * @throws IOException if writing fails
     */
    @Override
    public void write(byte[] bytes, int offset, int length) throws IOException {
      out.write(bytes, offset, length);
    }

    /**
     * Flushes only.
     *
     * @throws IOException if flushing fails
     */
    @Override
    public void close() throws IOException {
      flush();
    }
  }
}
