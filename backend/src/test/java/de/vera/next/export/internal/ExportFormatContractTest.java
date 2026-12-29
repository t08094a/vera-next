package de.vera.next.export.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.mandate.ExportedChange;
import de.vera.next.mandate.ExportedMandate;
import de.vera.next.shared.UserId;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.FileHeader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The generated {@code schema.json} against contracts/export-format.md, and example exports of both
 * kinds against it (005 tasks.md T027; FR-009, FR-010, SC-004).
 */
class ExportFormatContractTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Columns of „Mandat (beide Arten)“ in contracts/export-format.md. */
  private static final List<String> BOTH =
      List.of(
          "mandatsnummer",
          "status",
          "eingeschraenkt",
          "nichtPflichtigeAngabenGeloescht",
          "versicherungsnehmer.firma",
          "versicherungsnehmer.vorname",
          "versicherungsnehmer.nachname",
          "anschrift.strasse",
          "anschrift.hausnummer",
          "anschrift.postleitzahl",
          "anschrift.ort",
          "gueltigAb",
          "lastschrift",
          "bankverbindung.kontoinhaber",
          "bankverbindung.iban",
          "versicherungssummen.erntewert",
          "versicherungssummen.hausrat",
          "versicherungssummen.gesamt",
          "beendigung.art",
          "beendigung.eingangAm",
          "beendigung.endetAm",
          // Feature 019 (FR-016): in both kinds of export.
          "gewerblich");

  /** Columns of „Zusätzlich nur im Vollexport“. */
  private static final List<String> FULL_ONLY =
      List.of(
          "zustaendig",
          "versicherungsnehmer.telefon",
          "versicherungsnehmer.mobil",
          "versicherungsnehmer.email",
          "mitgliedSeit",
          "bemerkungOeffentlich",
          "bemerkungIntern",
          "optierend",
          "unterlagenAusgehaendigtAm");

  @TempDir Path directory;

  /** The schema names every field of the contract, the full-only ones only for a full export. */
  @Test
  @DisplayName("schema.json deckt jedes Feld des Vertrags ab")
  void schemaCoversContract() {
    List<String> tax = columns(ExportKind.TAX_AUDIT);
    List<String> full = columns(ExportKind.FULL);

    assertThat(tax).containsAll(BOTH).doesNotContainAnyElementsOf(FULL_ONLY);
    assertThat(full).containsAll(BOTH).containsAll(FULL_ONLY);
    assertThat(tax.stream().filter(c -> c.startsWith("versicherungssummen."))).hasSize(10);
    JsonNode schema = ExportFormat.schema(JSON, ExportKind.TAX_AUDIT);
    assertThat(schema.path("$schema").asString()).contains("2020-12");
    for (String name : List.of("mandatsnummer", "status", "anschrift")) {
      assertThat(schema.path("$defs").path("mandat").path("required").toString()).contains(name);
    }
  }

  /** 030 FR-032: the receipt of a revocation is a field of the history, a letter never is. */
  @Test
  @DisplayName("030: Termin der Rücknahme im Verlauf, Verweise auf Schreiben nie")
  void revocationInHistoryOnly() {
    for (ExportKind kind : ExportKind.values()) {
      ExportFormat.Field field = ExportFormat.historyField("termination.revokedOn", kind);
      assertThat(field).isNotNull();
      assertThat(field.name()).isEqualTo("beendigung.ruecknahmeEingegangenAm");
      assertThat(ExportFormat.fields(kind)).doesNotContain(field);
      assertThat(ExportFormat.historyField("termination.letter", kind)).isNull();
      assertThat(ExportFormat.historyField("termination.revocationLetter", kind)).isNull();
    }
  }

  /** 039 FR-013: the reason of a correction is a field of the history of the full export only. */
  @Test
  @DisplayName("039: Begründung der Berichtigung nur im Verlauf des Vollexports")
  void correctionInFullHistoryOnly() {
    ExportFormat.Field field =
        ExportFormat.historyField("documentsHandoverReason", ExportKind.FULL);

    assertThat(field).isNotNull();
    assertThat(field.name()).isEqualTo("unterlagenAusgehaendigtBegruendung");
    assertThat(ExportFormat.fields(ExportKind.FULL)).doesNotContain(field);
    assertThat(ExportFormat.historyNames(ExportKind.FULL)).contains(field.name());
    assertThat(ExportFormat.historyField("documentsHandoverReason", ExportKind.TAX_AUDIT)).isNull();
    assertThat(ExportFormat.historyNames(ExportKind.TAX_AUDIT)).doesNotContain(field.name());
    assertThat(ExportFormat.action("HANDOVER_CORRECTED")).isEqualTo("AUSHAENDIGUNG_BERICHTIGT");
  }

  /** 049 FR-018: a transfer with its reason belongs to the history of the full export only. */
  @Test
  @DisplayName("049: Übergabe mit Grund nur im Verlauf des Vollexports, ohne Kennungen")
  void transferInFullHistoryOnly() {
    ExportFormat.Field field = ExportFormat.historyField("transferReason", ExportKind.FULL);

    assertThat(field).isNotNull();
    assertThat(field.name()).isEqualTo("uebergabe.grund");
    assertThat(ExportFormat.fields(ExportKind.FULL)).doesNotContain(field);
    assertThat(ExportFormat.historyNames(ExportKind.FULL)).contains(field.name());
    assertThat(ExportFormat.historyField("transferReason", ExportKind.TAX_AUDIT)).isNull();
    for (ExportKind kind : ExportKind.values()) {
      assertThat(ExportFormat.historyField("ownerId", kind)).isNull();
      assertThat(ExportFormat.historyField("transferredBy", kind)).isNull();
    }
    assertThat(ExportFormat.action("TRANSFERRED")).isEqualTo("UEBERGEBEN");
    assertThat(
            java.util.Arrays.stream(de.vera.next.mandate.TransferReason.values())
                .map(reason -> ExportFormat.transferReason(reason.name())))
        .containsExactly(
            "WUNSCH_DES_MITGLIEDS", "UMZUG_DES_MITGLIEDS", "NACHFOLGE", "AUSFALL", "ANDERER_GRUND");
  }

  /** 040 FR-015: day and note of a review belong to the full export only. */
  @Test
  @DisplayName("040: Tag der Überprüfung und Vermerk nur im Vollexport, Vermerk nur im Verlauf")
  void reviewInFullExportOnly() {
    ExportFormat.Field day = ExportFormat.historyField("sumsReviewedOn", ExportKind.FULL);
    ExportFormat.Field note = ExportFormat.historyField("sumsReviewNote", ExportKind.FULL);

    assertThat(day).isNotNull();
    assertThat(day.name()).isEqualTo("summenUeberprueftAm");
    assertThat(ExportFormat.fields(ExportKind.FULL)).contains(day);
    assertThat(note).isNotNull();
    assertThat(note.name()).isEqualTo("summenUeberprueftVermerk");
    assertThat(ExportFormat.fields(ExportKind.FULL)).doesNotContain(note);
    assertThat(ExportFormat.historyField("sumsReviewedOn", ExportKind.TAX_AUDIT)).isNull();
    assertThat(ExportFormat.historyField("sumsReviewNote", ExportKind.TAX_AUDIT)).isNull();
    assertThat(ExportFormat.historyNames(ExportKind.TAX_AUDIT))
        .doesNotContain("summenUeberprueftAm", "summenUeberprueftVermerk");
    assertThat(ExportFormat.action("SUMS_REVIEWED")).isEqualTo("SUMMEN_UEBERPRUEFT");
  }

  /**
   * 042 FR-019: reason and dates of a change of policyholder are fields of the history of both
   * exports, the handover of the full one only; the reason has fixed German values.
   */
  @Test
  @DisplayName("042: Wechsel des Versicherungsnehmers im Verlauf, Aushändigung nur im Vollexport")
  void policyholderChangeInHistoryOnly() {
    for (ExportKind kind : ExportKind.values()) {
      assertThat(ExportFormat.historyNames(kind))
          .contains(
              "versicherungsnehmerwechsel.grund",
              "versicherungsnehmerwechsel.uebergangAm",
              "versicherungsnehmerwechsel.kenntnisAm",
              "versicherungsnehmerwechsel.lastschriftBisheriger");
      ExportFormat.Field reason = ExportFormat.historyField("policyholderChange.reason", kind);
      assertThat(reason).isNotNull();
      assertThat(reason.name()).isEqualTo("versicherungsnehmerwechsel.grund");
      assertThat(ExportFormat.fields(kind)).doesNotContain(reason);
    }
    String handover = "versicherungsnehmerwechsel.unterlagenAusgehaendigtAm";
    assertThat(ExportFormat.historyNames(ExportKind.FULL)).contains(handover);
    assertThat(ExportFormat.historyNames(ExportKind.TAX_AUDIT)).doesNotContain(handover);
    assertThat(ExportFormat.changeReason("FARM_TRANSFER")).isEqualTo("HOFUEBERGABE");
    assertThat(ExportFormat.changeReason("INHERITANCE")).isEqualTo("ERBFALL");
    assertThat(ExportFormat.action("POLICYHOLDER_CHANGED"))
        .isEqualTo("VERSICHERUNGSNEHMER_GEWECHSELT");
    assertThat(ExportFormat.action("POLICYHOLDER_CHANGE_WITHDRAWN"))
        .isEqualTo("WECHSEL_ZURUECKGENOMMEN");
  }

  /** 045 FR-019: setting to 0,00 € and lifting are named in both exports. */
  @Test
  @DisplayName("045: Vorgang „auf null gesetzt“ und aufgehobene Version in beiden Exporten")
  void zeroVersion() {
    assertThat(ExportFormat.action("MANDATE_ZEROED")).isEqualTo("AUF_NULL_GESETZT");
    assertThat(ExportFormat.liftedReason("REVOKED")).isEqualTo("RUECKNAHME");
    assertThat(ExportFormat.liftedReason("RECORDED_IN_ERROR")).isEqualTo("IRRTUEMLICH_ERFASST");
    for (ExportKind kind : ExportKind.values()) {
      ExportFormat.Field field = ExportFormat.historyField("versionLifted", kind);
      assertThat(field).isNotNull();
      assertThat(field.name()).isEqualTo("version.aufgehoben");
      assertThat(ExportFormat.fields(kind)).doesNotContain(field);
      JsonNode version = ExportFormat.schema(JSON, kind).path("$defs").path("version");
      assertThat(version.path("properties").has("aufgehobenAm")).isTrue();
      assertThat(version.path("properties").path("aufhebungsgrund").path("enum")).hasSize(2);
      assertThat(version.path("required").toString()).doesNotContain("aufgehobenAm");
    }
  }

  /** 042 FR-011, FR-012: both kinds of the acquirer; the former kind for death is ordinary. */
  @Test
  @DisplayName("042: Kündigungsarten des Erwerbers, frühere Art Todesfall ist die reguläre")
  void terminationKinds() {
    assertThat(ExportFormat.termination("ORDINARY")).isEqualTo("KUENDIGUNG");
    assertThat(ExportFormat.termination("DEATH")).isEqualTo("KUENDIGUNG");
    assertThat(ExportFormat.termination("ACQUIRER_IMMEDIATE"))
        .isEqualTo("KUENDIGUNG_ERWERBER_SOFORT");
    assertThat(ExportFormat.termination("ACQUIRER_YEAR_END"))
        .isEqualTo("KUENDIGUNG_ERWERBER_JAHRESENDE");
  }

  /**
   * Example exports of both kinds validate against their schema; formats of FR-010.
   *
   * @throws IOException if writing fails
   */
  @Test
  @DisplayName("Beispielexport validiert; Beträge, Daten, Zeitpunkte nach FR-010")
  void examplesValidate() throws IOException {
    for (ExportKind kind : ExportKind.values()) {
      Map<String, String> entries = write(kind);
      String schema = entries.get(ExportWriter.SCHEMA);
      String data = entries.get(ExportWriter.DATA);

      assertThat(
              SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                  .getSchema(schema)
                  .validate(data, InputFormat.JSON))
          .as(kind.name())
          .isEmpty();
      JsonNode json = JSON.readTree(data);
      JsonNode mandate = json.path("mandate").get(0);
      assertThat(json.path("version").asInt()).as("028: neue Namensfelder").isEqualTo(2);
      JsonNode holder = mandate.path("versicherungsnehmer");
      assertThat(holder.path("firma").asString()).isEqualTo("Huber GbR");
      assertThat(holder.path("vorname").asString()).isEqualTo("Erika");
      assertThat(holder.path("nachname").asString()).isEqualTo("Mustermann-Testhof");
      assertThat(holder.has("name")).isFalse();
      assertThat(mandate.path("versicherungssummen").path("erntewert").asString())
          .isEqualTo("1000.50");
      assertThat(mandate.path("versicherungssummen").path("hausrat").asString()).isEqualTo("7.00");
      assertThat(mandate.path("gueltigAb").asString()).isEqualTo("2026-01-01");
      assertThat(mandate.path("lastschrift").isBoolean()).isTrue();
      assertThat(json.path("erzeugtAm").asString()).isEqualTo("2027-03-01T09:15:00Z");
      JsonNode change = json.path("verlauf").get(0);
      assertThat(change.path("zeitpunkt").asString()).isEqualTo("2026-02-01T08:00:00Z");
      assertThat(change.path("vorgang").asString()).isEqualTo("GEAENDERT");
      assertThat(change.path("feld").asString()).isEqualTo("anschrift.ort");
      assertThat(json.path("kontrollsummen").path("verlauf").asInt()).isEqualTo(1);
      assertThat(json.path("kontrollsummen").path("summeVersicherungssummen").asString())
          .isEqualTo("2016.50");
      assertThat(mandate.has("zustaendig")).isEqualTo(kind == ExportKind.FULL);
      assertThat(mandate.path("versicherungsnehmer").has("email"))
          .isEqualTo(kind == ExportKind.FULL);
    }
  }

  /**
   * Positions are exported without photo and internal note; the export for the tax authority holds
   * only the fields with retention duty (010 FR-031, FR-032); machines and measures as in 011
   * FR-033; harvest values as in 014 data-model.md „Export“.
   *
   * @throws IOException if writing fails
   */
  @Test
  @DisplayName("Positionen ohne Foto und interne Bemerkung")
  void positions() throws IOException {
    for (ExportKind kind : ExportKind.values()) {
      String data = write(kind).get(ExportWriter.DATA);
      JsonNode positions = JSON.readTree(data).path("mandate").get(0).path("positionen");
      JsonNode position = byKind(positions, "KFZ");

      assertThat(position.path("art").asString()).isEqualTo("KFZ");
      assertThat(position.path("versicherungssumme").asString()).isEqualTo("totesInventar");
      assertThat(position.path("betrag").asString()).isEqualTo("25000.00");
      assertThat(position.path("anzahl").asInt()).isEqualTo(2);
      assertThat(position.path("fahrzeug").path("kennzeichen").asString()).isEqualTo("AN-XY 123");
      assertThat(position.path("fahrzeug").path("art").asString()).isEqualTo("ZUGMASCHINE");
      assertThat(position.has("sortierung")).isEqualTo(kind == ExportKind.FULL);
      assertThat(position.path("vorlage").asString(""))
          .as("037: only in the full export")
          .isEqualTo(kind == ExportKind.FULL ? "Schlepper" : "");
      assertThat(data).doesNotContain("geheim").doesNotContain("BBBBBBBBBBBBBBBBBBBBBB");

      JsonNode machine = byKind(positions, "MASCHINE");
      assertThat(machine.path("maschine").path("fabrikat").asString()).isEqualTo("Kotte");
      assertThat(machine.path("maschine").path("baujahr").asInt()).isEqualTo(2015);
      assertThat(machine.path("maschine").path("art").asString()).isEqualTo("LADE_TRANSPORTGERAET");
      assertThat(machine.path("menge").path("wert").asString()).isEqualTo("18.5");
      assertThat(machine.path("menge").path("einheit").asString()).isEqualTo("M3");
      JsonNode item = machine.path("einzelstueck");
      assertThat(item.path("ueberwiegendAusserhalb").isBoolean()).isTrue();
      assertThat(item.path("ueberwiegendAusserhalb").asBoolean()).isTrue();
      assertThat(item.path("fremdarbeitendeBruchteilsgemeinschaft").asBoolean()).isFalse();
      assertThat(item.path("preis").asString()).isEqualTo("11900.00");

      JsonNode harvest = byKind(positions, "ERNTEWERT").path("erntewert");
      assertThat(harvest.path("fruchtart").asString()).isEqualTo("SONDERKULTUR");
      assertThat(harvest.path("flaeche").asString()).isEqualTo("2");
      assertThat(harvest.path("ertragJeHa").asString()).isEqualTo("1500");
      assertThat(harvest.path("ertragseinheit").asString()).isEqualTo("KG");
      assertThat(harvest.path("preis").asString()).isEqualTo("7.5");
      assertThat(harvest.has("menge")).isFalse();
    }
  }

  /**
   * Groups appear in {@code gruppen}, also without positions, and positions name their group (015
   * FR-009); the sort order only in the full export.
   *
   * @throws IOException if writing fails
   */
  @Test
  @DisplayName("Gruppen in gruppen und an den Positionen")
  void groups() throws IOException {
    for (ExportKind kind : ExportKind.values()) {
      String data = write(kind).get(ExportWriter.DATA);
      JsonNode mandate = JSON.readTree(data).path("mandate").get(0);
      JsonNode groups = mandate.path("gruppen");

      assertThat(groups).hasSize(4);
      JsonNode stable = groupOfKind(groups, "RINDERSTALL");
      assertThat(stable.path("versicherungssumme").asString()).isEqualTo("totesInventar");
      assertThat(stable.path("bezeichnung").asString()).isEqualTo("Rinderstall Nord");
      assertThat(stable.has("sortierung")).isEqualTo(kind == ExportKind.FULL);
      assertThat(groupOfKind(groups, "KUECHE").path("versicherungssumme").asString())
          .isEqualTo("hausrat");
      assertThat(byKind(mandate.path("positionen"), "KFZ").path("gruppe").asString())
          .isEqualTo("Rinderstall Nord");
      assertThat(byKind(mandate.path("positionen"), "MASCHINE").has("gruppe")).isFalse();
    }
  }

  /**
   * Buildings appear in {@code gebaeude} in their order; groups and positions under the household
   * contents name their building, the standard groups have their own kinds (016 research R9).
   *
   * @throws IOException if writing fails
   */
  @Test
  @DisplayName("Gebäude in gebaeude, an Gruppen und Positionen des Hausrats; Standardgruppen")
  void buildings() throws IOException {
    for (ExportKind kind : ExportKind.values()) {
      String data = write(kind).get(ExportWriter.DATA);
      JsonNode mandate = JSON.readTree(data).path("mandate").get(0);

      JsonNode buildings = mandate.path("gebaeude");
      assertThat(buildings).hasSize(2);
      assertThat(buildings.get(0).path("bezeichnung").asString()).isEqualTo("Wohnhaus");
      assertThat(buildings.get(1).path("bezeichnung").asString()).isEqualTo("Altenteil");
      JsonNode groups = mandate.path("gruppen");
      assertThat(groupOfKind(groups, "KUECHE").path("gebaeude").asString()).isEqualTo("Wohnhaus");
      assertThat(groupOfKind(groups, "SONSTIGES_HAUSRAT").path("gebaeude").asString())
          .isEqualTo("Altenteil");
      assertThat(groupOfKind(groups, "NICHT_HAUSEIGENTUM").path("bezeichnung").asString())
          .isEqualTo("Nicht Hauseigent. o. häusliches Inventar");
      assertThat(groupOfKind(groups, "RINDERSTALL").has("gebaeude")).isFalse();
      JsonNode clothes = byTitle(mandate.path("positionen"), "Kleider");
      assertThat(clothes.path("gruppe").asString()).isEqualTo("Sonstiges häusliches Inventar");
      assertThat(clothes.path("gebaeude").asString()).isEqualTo("Altenteil");
      assertThat(byKind(mandate.path("positionen"), "KFZ").has("gebaeude")).isFalse();
    }
  }

  /**
   * The position with a title.
   *
   * @param positions the positions of the file
   * @param title the title
   * @return the position
   */
  private static JsonNode byTitle(JsonNode positions, String title) {
    for (JsonNode position : positions) {
      if (title.equals(position.path("titel").asString())) {
        return position;
      }
    }
    throw new AssertionError("no position " + title);
  }

  /**
   * The group of a kind.
   *
   * @param groups the groups of the file
   * @param kind the kind in the file
   * @return the first group of that kind
   */
  private static JsonNode groupOfKind(JsonNode groups, String kind) {
    for (JsonNode group : groups) {
      if (kind.equals(group.path("art").asString())) {
        return group;
      }
    }
    throw new AssertionError("No group of kind " + kind);
  }

  /**
   * The position of a kind.
   *
   * @param positions the positions of the file
   * @param kind the kind
   * @return the first position of that kind
   */
  private static JsonNode byKind(JsonNode positions, String kind) {
    for (JsonNode position : positions) {
      if (kind.equals(position.path("art").asString())) {
        return position;
      }
    }
    throw new AssertionError("No position of kind " + kind);
  }

  /** An amount with more than two decimals would need rounding and is refused. */
  @Test
  @DisplayName("keine Rundung von Beträgen")
  void noRounding() {
    Map<String, String> values = new LinkedHashMap<>(values());
    values.put("insuredSums.harvestValue", "1.005");

    assertThatThrownBy(() -> write(ExportKind.TAX_AUDIT, values))
        .isInstanceOf(ArithmeticException.class);
  }

  /**
   * The columns of a mandate of the generated schema.
   *
   * @param kind the kind
   * @return the leaf names in point notation
   */
  private static List<String> columns(ExportKind kind) {
    JsonNode mandate = ExportFormat.schema(JSON, kind).path("$defs").path("mandat");
    List<String> columns = new ArrayList<>();
    for (Map.Entry<String, JsonNode> property : mandate.path("properties").properties()) {
      if ("object".equals(property.getValue().path("type").asString())) {
        for (Map.Entry<String, JsonNode> inner :
            property.getValue().path("properties").properties()) {
          columns.add(property.getKey() + "." + inner.getKey());
        }
      } else {
        columns.add(property.getKey());
      }
    }
    return columns;
  }

  /**
   * Writes an example export with one mandate.
   *
   * @param kind the kind
   * @return name to content of each entry
   * @throws IOException if writing fails
   */
  private Map<String, String> write(ExportKind kind) throws IOException {
    return write(kind, values());
  }

  /**
   * Writes an example export with one mandate.
   *
   * @param kind the kind
   * @param values the values of the mandate
   * @return name to content of each entry
   * @throws IOException if writing fails
   */
  private Map<String, String> write(ExportKind kind, Map<String, String> values)
      throws IOException {
    Path file = directory.resolve(kind + ".zip");
    Files.deleteIfExists(file);
    Map<String, String> fullValues = new LinkedHashMap<>(values);
    if (kind == ExportKind.TAX_AUDIT) {
      fullValues
          .keySet()
          .removeIf(key -> key.startsWith("policyholder.contact") || key.endsWith("Note"));
    }
    ExportedMandate mandate =
        new ExportedMandate(
            12345,
            "TERMINATED",
            false,
            false,
            fullValues,
            kind == ExportKind.FULL ? UserId.random() : null,
            List.of(
                new ExportedChange(
                    Instant.parse("2026-02-01T08:00:00Z"),
                    "UPDATED",
                    "address.city",
                    "München",
                    "Augsburg")));
    try (EncryptedArchive archive = EncryptedArchive.create(file, "PASSWORT".toCharArray());
        ExportWriter writer =
            new ExportWriter(
                archive,
                directory.resolve(kind + ".history"),
                JSON,
                new ExportWriter.Header(
                    kind,
                    Instant.parse("2027-03-01T09:15:00Z"),
                    ExportScope.period(
                        LocalDate.parse("2021-01-01"), LocalDate.parse("2026-12-31")),
                    null))) {
      writer.mandate(mandate, kind == ExportKind.FULL ? "vp.a" : null);
      writer.finish();
    }
    Map<String, String> entries = new LinkedHashMap<>();
    try (ZipFile zip = new ZipFile(file.toFile(), "PASSWORT".toCharArray())) {
      for (FileHeader header : zip.getFileHeaders()) {
        try (InputStream in = zip.getInputStream(header)) {
          entries.put(header.getFileName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
      }
    }
    return entries;
  }

  /**
   * Values of a complete mandate as the mandate module hands them out.
   *
   * @return the values
   */
  private static Map<String, String> values() {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("policyholder.company", "Huber GbR");
    values.put("policyholder.firstName", "Erika");
    values.put("policyholder.lastName", "Mustermann-Testhof");
    values.put("policyholder.contact.email", "erika@example.org");
    values.put("address.street", "Musterweg");
    values.put("address.houseNumber", "12a");
    values.put("address.postalCode", "80331");
    values.put("address.city", "München");
    values.put("directDebit", "true");
    values.put("bankAccount.accountHolder", "Erika Mustermann");
    values.put("bankAccount.iban", "DE89370400440532013000");
    values.put("validFrom", "2026-01-01");
    values.put("memberSince", "2010-05-01");
    values.put("publicNote", "öffentlich");
    values.put("internalNote", "intern");
    values.put("vatDeductible", "false");
    values.put("insuredSums.harvestValue", "1000.50");
    for (String sum :
        List.of(
            "deadStock",
            "deadStockCommercial",
            "deadStockSingleItems",
            "livestock",
            "precautionaryCover",
            "fireBrigadeCosts",
            "clearanceAndSalvageCosts")) {
      values.put("insuredSums." + sum, "0");
    }
    values.put("insuredSums.householdContents", "7");
    values.put("insuredSums.total", "2016.50");
    values.put("termination.kind", "ORDINARY");
    values.put("termination.endsOn", "2026-12-31");
    values.put("termination.receivedOn", "2026-03-01");
    values.put("documentsHandedOverOn", "2026-02-01");
    String position = "positions.AAAAAAAAAAAAAAAAAAAAAA.";
    values.put(position + "kind", "VEHICLE");
    values.put(position + "insuredSum", "deadStock");
    values.put(position + "title", "Traktor");
    values.put(position + "amount", "25000.00");
    values.put(position + "quantity", "2");
    values.put(position + "sortOrder", "10");
    values.put(position + "template", "Schlepper");
    values.put(position + "publicNote", "für den VN");
    values.put(position + "internalNote", "geheim");
    values.put(position + "photo", "BBBBBBBBBBBBBBBBBBBBBB");
    values.put(position + "vehicle.registrationPlate", "AN-XY 123");
    values.put(position + "vehicle.vehicleType", "TRACTOR");
    values.put(position + "vehicle.firstRegistration", "2019-04-01");
    values.put(position + "groupId", "EEEEEEEEEEEEEEEEEEEEEE");
    values.put("groups.EEEEEEEEEEEEEEEEEEEEEE.insuredSum", "deadStock");
    values.put("groups.EEEEEEEEEEEEEEEEEEEEEE.kind", "CATTLE_STABLE");
    values.put("groups.EEEEEEEEEEEEEEEEEEEEEE.name", "Rinderstall Nord");
    values.put("groups.EEEEEEEEEEEEEEEEEEEEEE.sortOrder", "1");
    values.put("groups.FFFFFFFFFFFFFFFFFFFFFF.insuredSum", "householdContents");
    values.put("groups.FFFFFFFFFFFFFFFFFFFFFF.kind", "KITCHEN");
    values.put("groups.FFFFFFFFFFFFFFFFFFFFFF.name", "Küche");
    values.put("groups.FFFFFFFFFFFFFFFFFFFFFF.buildingId", "HHHHHHHHHHHHHHHHHHHHHH");
    values.put("groups.FFFFFFFFFFFFFFFFFFFFFF.position", "1");
    values.put("groups.GGGGGGGGGGGGGGGGGGGGGG.insuredSum", "householdContents");
    values.put("groups.GGGGGGGGGGGGGGGGGGGGGG.kind", "HOUSEHOLD_MISC");
    values.put("groups.GGGGGGGGGGGGGGGGGGGGGG.name", "Sonstiges häusliches Inventar");
    values.put("groups.GGGGGGGGGGGGGGGGGGGGGG.buildingId", "IIIIIIIIIIIIIIIIIIIIII");
    values.put("groups.JJJJJJJJJJJJJJJJJJJJJJ.insuredSum", "householdContents");
    values.put("groups.JJJJJJJJJJJJJJJJJJJJJJ.kind", "HOUSEHOLD_NON_OWNER");
    values.put("groups.JJJJJJJJJJJJJJJJJJJJJJ.name", "Nicht Hauseigent. o. häusliches Inventar");
    values.put("groups.JJJJJJJJJJJJJJJJJJJJJJ.buildingId", "IIIIIIIIIIIIIIIIIIIIII");
    values.put("buildings.IIIIIIIIIIIIIIIIIIIIII.name", "Altenteil");
    values.put("buildings.IIIIIIIIIIIIIIIIIIIIII.position", "2");
    values.put("buildings.HHHHHHHHHHHHHHHHHHHHHH.name", "Wohnhaus");
    values.put("buildings.HHHHHHHHHHHHHHHHHHHHHH.position", "1");
    String clothes = "positions.KKKKKKKKKKKKKKKKKKKKKK.";
    values.put(clothes + "kind", "GENERAL");
    values.put(clothes + "insuredSum", "householdContents");
    values.put(clothes + "title", "Kleider");
    values.put(clothes + "amount", "7.00");
    values.put(clothes + "quantity", "1");
    values.put(clothes + "groupId", "GGGGGGGGGGGGGGGGGGGGGG");
    String machine = "positions.CCCCCCCCCCCCCCCCCCCCCC.";
    values.put(machine + "kind", "MACHINE");
    values.put(machine + "insuredSum", "deadStock");
    values.put(machine + "title", "Güllefass");
    values.put(machine + "amount", "12000.00");
    values.put(machine + "quantity", "1");
    values.put(machine + "machine.manufacturer", "Kotte");
    values.put(machine + "machine.yearOfManufacture", "2015");
    values.put(machine + "machine.machineType", "LOADING_AND_TRANSPORT");
    values.put(machine + "measure.value", "18.5");
    values.put(machine + "measure.unit", "CUBIC_METRE");
    values.put(machine + "singleItem.mostlyUsedOutside", "true");
    values.put(machine + "singleItem.contractingCommunity", "false");
    values.put(machine + "singleItem.price", "11900");
    String harvest = "positions.DDDDDDDDDDDDDDDDDDDDDD.";
    values.put(harvest + "kind", "HARVEST");
    values.put(harvest + "insuredSum", "harvestValue");
    values.put(harvest + "title", "Hopfen");
    values.put(harvest + "amount", "22500.00");
    values.put(harvest + "quantity", "1");
    values.put(harvest + "harvest.cropType", "SPECIAL_CROP");
    values.put(harvest + "harvest.area", "2");
    values.put(harvest + "harvest.yieldPerHectare", "1500");
    values.put(harvest + "harvest.yieldUnit", "KILOGRAM");
    values.put(harvest + "harvest.price", "7.5");
    return values;
  }
}
