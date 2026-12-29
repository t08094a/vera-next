package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.LetterTestFiles;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.MongoTestSupport;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/**
 * Content of an export for the tax audit (005 tasks.md T029; FR-003 to FR-010, FR-012, FR-017;
 * contracts/export-format.md): created, downloaded, opened with the password, valid against its
 * schema, checksums right, special characters unchanged, nothing changed in the database.
 */
class ExportContentIT extends ExportWebTest {

  /** Name with umlauts, ß and quotes; control characters are refused when a mandate is saved. */
  private static final String SPECIAL = "Müller-Groß \"Hof\" 'Süd' – ÄÖÜ";

  /**
   * Exports all mandates and checks file, fields and checksums.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Export erzeugen, öffnen, gegen schema.json prüfen, Kontrollsummen stimmen")
  void contentAndChecksums() throws Exception {
    TrustedPerson person = exporter();
    String first = createClosedMandate(person);
    String second = createClosedMandate(person, withName(SPECIAL));
    storeDirectly(second, new Document("termination", termination()));
    Map<String, Long> before = counts();

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("READY");
    MvcResult file = download(person, finished.id());
    assertThat(file.getResponse().getStatus()).isEqualTo(200);
    assertThat(file.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(file.getResponse().getHeader("Content-Disposition"))
        .matches("attachment; filename=\"vera-export-\\d{4}-\\d{2}-\\d{2}-finanzbehoerde\\.zip\"");
    byte[] archive = file.getResponse().getContentAsByteArray();
    Map<String, String> entries = open(archive, finished.password());
    assertThat(entries).containsOnlyKeys("export.json", "schema.json", "LIESMICH.txt");
    assertThat(entries.get("LIESMICH.txt")).contains("7-Zip", "AES-256");

    String data = entries.get("export.json");
    assertThat(validate(entries.get("schema.json"), data)).isEmpty();
    JsonNode json = JSON.readTree(data);
    assertThat(json.path("art").asString()).isEqualTo("FINANZBEHOERDE");
    assertThat(json.path("umfang").path("typ").asString()).isEqualTo("ALLE");
    JsonNode mandates = json.path("mandate");
    assertThat(mandates.size()).isEqualTo(2);
    JsonNode one = mandates.get(0);
    assertThat(one.path("versicherungsnehmer").path("nachname").asString())
        .isEqualTo(MandateTestData.NAME);
    assertThat(one.path("versicherungsnehmer").has("email")).isFalse();
    assertThat(one.has("bemerkungIntern")).isFalse();
    assertThat(one.has("zustaendig")).isFalse();
    assertThat(one.path("bankverbindung").path("iban").asString()).isEqualTo(MandateTestData.IBAN);
    assertThat(one.path("versicherungssummen").path("erntewert").asString()).isEqualTo("0.00");
    assertThat(one.path("status").asString()).isEqualTo("AKTIV");
    JsonNode two = mandates.get(1);
    assertThat(two.path("versicherungsnehmer").path("nachname").asString()).isEqualTo(SPECIAL);
    assertThat(two.path("status").asString()).isEqualTo("GEKUENDIGT");
    assertThat(two.path("beendigung").path("art").asString()).isEqualTo("KUENDIGUNG");
    assertThat(two.path("beendigung").path("endetAm").asString()).isEqualTo("2026-12-31");

    BigDecimal total =
        new BigDecimal(one.path("versicherungssummen").path("gesamt").asString())
            .add(new BigDecimal(two.path("versicherungssummen").path("gesamt").asString()));
    JsonNode sums = json.path("kontrollsummen");
    assertThat(sums.path("mandate").asInt()).isEqualTo(2);
    assertThat(json.path("verlauf").size()).as("Anlage beider Mandate").isPositive();
    assertThat(sums.path("verlauf").asInt()).isEqualTo(json.path("verlauf").size());
    assertThat(finished.state().path("counts").path("history").asInt())
        .isEqualTo(json.path("verlauf").size());
    assertThat(json.path("verlauf").toString())
        .doesNotContain("versicherungsnehmer.email")
        .contains("ANGELEGT", "versicherungsnehmer.nachname");
    assertThat(sums.path("summeVersicherungssummen").asString()).isEqualTo(total.toPlainString());
    JsonNode counts = finished.state().path("counts");
    assertThat(counts.path("mandates").asInt()).isEqualTo(2);
    assertThat(counts.path("insuredSumTotal").asString()).isEqualTo(total.toPlainString());
    assertThat(data).doesNotContain(first).doesNotContain(second);
    assertThat(counts()).isEqualTo(before);
  }

  /**
   * Each mandate becomes one row with fixed columns: the leaves of every mandate are a subset of
   * the columns named by the schema (SC-004).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("jede Zeile hat feste Spalten nach schema.json")
  void tabular() throws Exception {
    TrustedPerson person = exporter();
    createClosedMandate(person);
    Finished finished = export(person, TAX_AUDIT_ALL);
    Map<String, String> entries =
        open(
            download(person, finished.id()).getResponse().getContentAsByteArray(),
            finished.password());
    JsonNode schema = JSON.readTree(entries.get("schema.json"));
    List<String> columns = ExportFormatColumns.columns(schema.path("$defs").path("mandat"));

    JsonNode mandate = JSON.readTree(entries.get("export.json")).path("mandate").get(0);

    assertThat(columns).containsAll(ExportFormatColumns.leaves(mandate));
    assertThat(columns).contains("mandatsnummer", "anschrift.ort", "versicherungssummen.gesamt");
  }

  /**
   * 030 FR-032: the receipt of a revocation and both corrections stand in the history; letters
   * never leave with an export.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("030: Rücknahme mit Termin und Berichtigungen im Verlauf, Schreiben nie im Export")
  void revocationsAndLetters() throws Exception {
    TrustedPerson person = exporter();
    String id = createClosedMandate(person);
    String path = "/api/mandates/" + id;
    String termination =
        "\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-10\"}";
    for (String[] step :
        new String[][] {
          {"/termination", termination},
          {"/termination/revocation", "\"receivedOn\":\"2026-04-02\"}"},
          {"/termination/revocation/error", "\"confirmed\":true,\"archivesImmediately\":false}"},
          {"/termination/error", "\"confirmed\":true}"},
        }) {
      clock.advance(java.time.Duration.ofMinutes(1));
      if ("/termination/revocation".equals(step[0])) {
        storeLetter(person, path);
        // 044 FR-042: signed documents and their history stay out of every export.
        MvcResult stored =
            person
                .browser()
                .send(
                    de.vera.next.mandate.SignedDocumentRequests.store(
                        path + "/documents",
                        "{\"kind\":\"OTHER\",\"label\":\"Vollmacht\"}",
                        LetterTestFiles.pdf(1, "Schreiben")));
        assertThat(stored.getResponse().getStatus()).isEqualTo(201);
      }
      MvcResult result =
          postJson(person, path + step[0], "{\"version\":" + versionOf(person, id) + "," + step[1]);
      assertThat(result.getResponse().getStatus()).as(step[0]).isEqualTo(200);
    }

    Finished finished = export(person, TAX_AUDIT_ALL);
    Map<String, String> entries =
        open(
            download(person, finished.id()).getResponse().getContentAsByteArray(),
            finished.password());

    String data = entries.get("export.json");
    assertThat(validate(entries.get("schema.json"), data)).isEmpty();
    List<String> changes = new java.util.ArrayList<>();
    for (JsonNode entry : JSON.readTree(data).path("verlauf")) {
      if ("beendigung.ruecknahmeEingegangenAm".equals(entry.path("feld").asString())) {
        changes.add(
            entry.path("vorgang").asString()
                + " "
                + entry.path("alterWert").asString("-")
                + " "
                + entry.path("neuerWert").asString("-"));
      }
    }
    assertThat(changes)
        .containsExactly(
            "KUENDIGUNG_ZURUECKGENOMMEN - 2026-04-02",
            "RUECKNAHME_IRRTUEMLICH_ERFASST 2026-04-02 -");
    assertThat(data)
        .contains("KUENDIGUNG_IRRTUEMLICH_ERFASST")
        .doesNotContain("LETTER_")
        .doesNotContainIgnoringCase("letter")
        .doesNotContainIgnoringCase("signedDocument")
        .doesNotContain("SIGNED_DOCUMENT")
        .doesNotContain("Vollmacht")
        .doesNotContain("Schreiben");
  }

  /**
   * Stores a letter of the first termination.
   *
   * @param person the person
   * @param path the path of the mandate
   * @throws Exception if the request fails
   */
  private void storeLetter(TrustedPerson person, String path) throws Exception {
    String id = path.substring(path.lastIndexOf('/') + 1);
    MvcResult result =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put(path + "/terminations/1/letters/termination")
                    .param("version", Long.toString(versionOf(person, id)))
                    .contentType(MediaType.APPLICATION_PDF)
                    .content(LetterTestFiles.pdf(1, "Schreiben")));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Validates data against the schema of the archive.
   *
   * @param schema the schema
   * @param data the data
   * @return the errors
   */
  static List<Error> validate(String schema, String data) {
    Schema compiled =
        SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema);
    return compiled.validate(data, InputFormat.JSON);
  }

  /**
   * The valid input with another name.
   *
   * @param name the name
   * @return the input
   */
  private static MandateInput withName(String name) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        new MandateInput.PolicyholderInput(null, null, name, v.policyholder().contact()),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * An ordinary termination at the end of 2026.
   *
   * @return the stored termination
   */
  private static Document termination() {
    return new Document("kind", "ORDINARY")
        .append("endsOn", "2026-12-31")
        .append("receivedOn", "2026-03-01");
  }

  /**
   * Numbers of documents that an export must not change.
   *
   * @return count per collection
   */
  private Map<String, Long> counts() {
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      MongoDatabase database = admin.getDatabase(MongoTestSupport.DATABASE);
      Map<String, Long> counts = new java.util.HashMap<>();
      for (String name : List.of("mandates", "change_log", "deletion_holds", "deletion_records")) {
        counts.put(name, database.getCollection(name).countDocuments());
      }
      return counts;
    }
  }
}
