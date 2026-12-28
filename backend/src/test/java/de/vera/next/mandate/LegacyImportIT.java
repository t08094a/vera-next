package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.legacy.LegacyPackageReader;
import de.vera.next.mandate.internal.legacy.LegacyTestFiles;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SlowConcurrentWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * Preview and import of files of the old system (024 US1 to US3, FR-002 to FR-014). Only the
 * artificial files of {@code src/test/resources/legacy} are used (FR-015).
 */
@ExtendWith(OutputCaptureExtension.class)
@SuppressWarnings("unchecked") // JsonPath returns a list for an indefinite path
class LegacyImportIT extends MandateIntegrationTest {

  private static final String PREVIEW = "/api/legacy-import/preview";
  private static final String IMPORT = "/api/legacy-import";

  /** Switches the import on, as an administrator would (024 FR-001). */
  @BeforeEach
  void switchOn() {
    switchImport(true);
  }

  /**
   * Sets the switch of the administrators directly in the database.
   *
   * @param enabled the state
   */
  private void switchImport(boolean enabled) {
    mongo
        .getCollection("organisation")
        .replaceOne(
            new Document("_id", "legacy_import"),
            new Document("_id", "legacy_import").append("enabled", enabled).append("version", 1L),
            new com.mongodb.client.model.ReplaceOptions().upsert(true));
  }

  /**
   * The entry ID of an artificial file.
   *
   * @param file the file name
   * @return SHA-256 in hexadecimal
   */
  private static String id(String file) {
    return LegacyPackageReader.sha256(LegacyTestFiles.read(file));
  }

  /**
   * Sends the preview of an artificial file.
   *
   * @param person the trusted person
   * @param file the file name
   * @return the result
   */
  private MvcResult preview(TrustedPerson person, String file) throws Exception {
    return preview(person, file, null);
  }

  /**
   * Sends the preview of an artificial file with entered numbers.
   *
   * @param person the trusted person
   * @param file the file name
   * @param assignments the JSON of the entered numbers, or {@code null}
   * @return the result
   */
  private MvcResult preview(TrustedPerson person, String file, @Nullable String assignments)
      throws Exception {
    MockMultipartHttpServletRequestBuilder request =
        multipart(PREVIEW)
            .file(new MockMultipartFile("file", file, null, LegacyTestFiles.read(file)));
    if (assignments != null) {
      request.file(
          new MockMultipartFile(
              "assignments",
              "",
              MediaType.APPLICATION_JSON_VALUE,
              assignments.getBytes(StandardCharsets.UTF_8)));
    }
    return person.browser().send(request);
  }

  /**
   * Sends the import of an artificial file.
   *
   * @param person the trusted person
   * @param file the file name
   * @param decisions the JSON of the decisions
   * @return the result
   */
  private MvcResult importFile(TrustedPerson person, String file, String decisions)
      throws Exception {
    return person
        .browser()
        .send(
            multipart(IMPORT)
                .file(new MockMultipartFile("file", file, null, LegacyTestFiles.read(file)))
                .file(
                    new MockMultipartFile(
                        "decisions",
                        "",
                        MediaType.APPLICATION_JSON_VALUE,
                        decisions.getBytes(StandardCharsets.UTF_8))));
  }

  /**
   * A decision without date and number.
   *
   * @param file the file name
   * @param action the action
   * @return the JSON
   */
  private static String decision(String file, String action) {
    return "{\"entryId\":\"" + id(file) + "\",\"action\":\"" + action + "\"}";
  }

  /**
   * Decisions that take over every file of {@code paket.zip}.
   *
   * @return the JSON
   */
  private static String importAll() {
    return "["
        + String.join(
            ",",
            decision("gueltig-1.vera", "IMPORT"),
            decision("gueltig-2.vera", "IMPORT"),
            decision("gueltig-3.vera", "IMPORT"),
            decision("beschaedigt.vera", "IMPORT"),
            "{\"entryId\":\""
                + id("ohne-ausdruck.vera")
                + "\",\"action\":\"IMPORT\",\"validFrom\":\"2026-05-01\"}",
            "{\"entryId\":\""
                + id("ohne-nummer.vera")
                + "\",\"action\":\"IMPORT\",\"newNumber\":true}")
        + "]";
  }

  /**
   * A value of one file of the preview.
   *
   * @param body the answer
   * @param file the file name
   * @param path the JSON path in the entry
   * @return the value as text
   */
  private static String entry(String body, String file, String path) {
    List<Object> values =
        JsonPath.read(body, "$.entries[?(@.entryId=='" + id(file) + "')]." + path);
    return String.valueOf(values.getFirst());
  }

  /**
   * A value of one file of the import.
   *
   * @param body the answer
   * @param file the file name
   * @param path the JSON path in the result
   * @return the value as text
   */
  private static String result(String body, String file, String path) {
    List<Object> values =
        JsonPath.read(body, "$.results[?(@.entryId=='" + id(file) + "')]." + path);
    return String.valueOf(values.getFirst());
  }

  /** The preview of the package shows each file and stores nothing (US1, FR-003). */
  @Test
  @DisplayName("Vorschau des Pakets je Datei, nichts gespeichert")
  void previewPackage() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = preview(person, "paket.zip");

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    String body = body(result);
    assertThat((List<?>) JsonPath.read(body, "$.entries")).hasSize(6);
    assertThat((List<String>) JsonPath.read(body, "$.skipped"))
        .containsExactly("Backup VERA Test/vera.pref");
    assertThat(entry(body, "gueltig-1.vera", "status")).isEqualTo("IMPORTABLE");
    assertThat(entry(body, "gueltig-1.vera", "mandateNumber")).isEqualTo("90001");
    assertThat(entry(body, "gueltig-1.vera", "policyholderName")).isEqualTo("Max Hof Testmann");
    assertThat(entry(body, "gueltig-1.vera", "totalSumNew")).isEqualTo("295400.00");
    assertThat(entry(body, "gueltig-1.vera", "lastPrintTotal")).isEqualTo("295400.00");
    assertThat(entry(body, "gueltig-1.vera", "validFrom")).isEqualTo("2026-07-08");
    assertThat(entry(body, "gueltig-1.vera", "positionCount")).isEqualTo("14");
    assertThat(entry(body, "gueltig-1.vera", "entryName"))
        .isEqualTo("Backup VERA Test/gueltig-1.vera");
    assertThat(entry(body, "beschaedigt.vera", "status")).isEqualTo("REJECTED");
    assertThat(entry(body, "beschaedigt.vera", "errors[0].code")).isEqualTo("FILE_UNREADABLE");
    assertThat(entry(body, "ohne-ausdruck.vera", "needsValidFrom")).isEqualTo("true");
    assertThat(entry(body, "ohne-nummer.vera", "needsMandateNumber")).isEqualTo("true");
    assertThat(count("mandates", new Document())).isZero();
    assertThat(count("change_log", new Document())).isZero();
    assertThat(
            count(
                "security_events",
                new Document("type", "LEGACY_IMPORT_PERFORMED")
                    .append("details.action", "PREVIEW")
                    .append("details.files", "6")))
        .isEqualTo(1);
  }

  /** 028 FR-024: company, first and last name arrive one by one; the company stays the holder. */
  @Test
  @DisplayName("028: Firma, Vorname und Nachname einzeln übernommen, Kontoinhaber bleibt die Firma")
  void importsAllThreeNames() throws Exception {
    TrustedPerson person = loggedIn();

    String body =
        body(
            importFile(
                person, "firma-konto.vera", "[" + decision("firma-konto.vera", "IMPORT") + "]"));

    assertThat(result(body, "firma-konto.vera", "outcome")).isEqualTo("IMPORTED");
    String mandate =
        body(get(person, "/api/mandates/" + result(body, "firma-konto.vera", "mandateId")));
    assertThat((String) JsonPath.read(mandate, "$.content.policyholder.company"))
        .isEqualTo("Agrar Konto GmbH");
    assertThat((String) JsonPath.read(mandate, "$.content.policyholder.firstName"))
        .isEqualTo("Max");
    assertThat((String) JsonPath.read(mandate, "$.content.policyholder.lastName"))
        .isEqualTo("Hof Konto");
    assertThat((String) JsonPath.read(mandate, "$.content.bankAccount.accountHolder"))
        .isEqualTo("Agrar Konto GmbH");
  }

  /** 037 FR-017: a position names the template of its article, also a withdrawn one. */
  @Test
  @DisplayName("037: übernommene Positionen nennen die Vorlage ihrer Artikelnummer")
  void positionsNameTheirTemplate() throws Exception {
    TrustedPerson person = loggedIn();
    String template = "Pflug_AAAAAAAAAAAAAAAA";
    mongo.insert(
        new Document("_id", template)
            .append("insuredSum", "deadStock")
            .append("title", "Pflug des Vereins")
            .append("kind", "MACHINE")
            .append("active", false)
            .append("legacyArticleId", "2121002100010")
            .append("version", 1L)
            .append("updatedAt", Date.from(clock.instant())),
        "position_templates");

    String body =
        body(
            importFile(person, "gueltig-1.vera", "[" + decision("gueltig-1.vera", "IMPORT") + "]"));

    assertThat(result(body, "gueltig-1.vera", "outcome")).isEqualTo("IMPORTED");
    String mandate =
        body(get(person, "/api/mandates/" + result(body, "gueltig-1.vera", "mandateId")));
    assertThat(
            (List<String>)
                JsonPath.read(mandate, "$.positions[?(@.templateId == '" + template + "')].title"))
        .containsExactly("Anbaupflug");
    assertThat((List<?>) JsonPath.read(mandate, "$.positions[?(@.templateId == null)]"))
        .hasSize(13);
  }

  /**
   * The import creates mandates with open version 1, the totals of the last print and an entry
   * {@code IMPORTED}; a damaged file does not stop the others (US1, FR-005, FR-007, FR-013).
   */
  @Test
  @DisplayName("Übernahme: offene Version 1, Gesamtsumme alt, Protokoll, Fehler einzeln")
  void importPackage() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = importFile(person, "paket.zip", importAll());

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    String body = body(result);
    assertThat((List<String>) JsonPath.read(body, "$.results[*].outcome"))
        .containsExactlyInAnyOrder(
            "IMPORTED", "IMPORTED", "IMPORTED", "REJECTED", "IMPORTED", "IMPORTED");
    String first = result(body, "gueltig-1.vera", "mandateId");
    String mandate = body(get(person, "/api/mandates/" + first));
    assertThat((Integer) JsonPath.read(mandate, "$.mandateNumber")).isEqualTo(90001);
    assertThat((Integer) JsonPath.read(mandate, "$.openVersion.number")).isEqualTo(1);
    assertThat((String) JsonPath.read(mandate, "$.totalSumPrevious")).isEqualTo("295400.00");
    assertThat((String) JsonPath.read(mandate, "$.totalSumNew")).isEqualTo("295400.00");
    assertThat((String) JsonPath.read(mandate, "$.content.validFrom")).isEqualTo("2026-07-08");
    assertThat((List<?>) JsonPath.read(mandate, "$.positions")).hasSize(14);
    assertThat((List<String>) JsonPath.read(mandate, "$.buildings[*].name"))
        .containsExactly("Wohnhaus");
    String withoutPrint = result(body, "ohne-ausdruck.vera", "mandateId");
    assertThat(
            (String)
                JsonPath.read(
                    body(get(person, "/api/mandates/" + withoutPrint)), "$.content.validFrom"))
        .isEqualTo("2026-05-01");
    assertThat(
            (String)
                JsonPath.read(
                    body(get(person, "/api/mandates/" + withoutPrint)), "$.totalSumPrevious"))
        .isEqualTo("0.00");
    assertThat(count("change_log", new Document("action", "IMPORTED"))).isEqualTo(5);
    assertThat(
            count(
                "security_events",
                new Document("type", "LEGACY_IMPORT_PERFORMED")
                    .append("details.action", "IMPORT")
                    .append("details.imported", "5")
                    .append("details.rejected", "1")))
        .isEqualTo(1);
    // The counter of new numbers stays above every number taken over (research R7).
    String created = createMandate(person);
    assertThat(
            (Integer)
                JsonPath.read(body(get(person, "/api/mandates/" + created)), "$.mandateNumber"))
        .isGreaterThan(90003);
  }

  /** Marked positions show the mark until they are saved once; they do not block closing. */
  @Test
  @DisplayName("Kennzeichnung „zur Prüfung“ bis zum Speichern, Abschluss möglich")
  void reviewMark() throws Exception {
    TrustedPerson person = loggedIn();
    String body =
        body(
            importFile(person, "gueltig-1.vera", "[" + decision("gueltig-1.vera", "IMPORT") + "]"));
    String id = result(body, "gueltig-1.vera", "mandateId");
    String mandate = body(get(person, "/api/mandates/" + id));
    assertThat((List<String>) JsonPath.read(mandate, "$.positions[?(@.importReview==true)].title"))
        .containsExactlyInAnyOrder("Totes Inventar", "Oldtimer-Schlepper");
    String positionId =
        ((List<String>) JsonPath.read(mandate, "$.positions[?(@.title=='Totes Inventar')].id"))
            .getFirst();

    MvcResult saved =
        person
            .browser()
            .send(
                put("/api/mandates/" + id + "/positions/" + positionId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"version\":"
                            + versionOf(person, id)
                            + ",\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"deadStock\","
                            + "\"title\":\"Totes Inventar\",\"amount\":\"2500.00\",\"quantity\":\"1\"}}"));

    assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
    assertThat(
            (List<String>) JsonPath.read(body(saved), "$.positions[?(@.importReview==true)].title"))
        .containsExactly("Oldtimer-Schlepper");
    assertThat(closeFirst(person, id, null).getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Version 1 of a mandate of the old system closes without handover and refuses one; so there is
   * never an objection (033 FR-013, T-H8).
   */
  @Test
  @DisplayName("033: übernommenes Mandat schließt ohne Aushändigung, mit Datum NOT_ALLOWED")
  void closesWithoutHandover() throws Exception {
    TrustedPerson person = loggedIn();
    String body =
        body(
            importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]"));
    String id = result(body, "gueltig-2.vera", "mandateId");
    assertThat(takenOver(person, id)).containsExactly(true);

    MvcResult refused = closeFirst(person, id, "2026-11-29");
    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].field"))
        .isEqualTo("documentsHandedOverOn");
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo("NOT_ALLOWED");

    MvcResult closed = closeFirst(person, id, null);
    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    assertThat((String) JsonPath.read(body(closed), "$.documentsHandedOverOn")).isNull();
    assertThat((String) JsonPath.read(body(closed), "$.objectionPossibleUntil")).isNull();
    assertThat(
            postJson(
                    person,
                    "/api/mandates/" + id + "/versions",
                    "{\"version\":" + versionOf(person, id) + "}")
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(takenOver(person, id)).isEmpty();
  }

  /** A mandate created here and replaced by a file is a mandate of the old system (033 FR-013). */
  @Test
  @DisplayName("033: durch Altsystem-Datei ersetztes Mandat schließt ohne Aushändigung")
  void replacedClosesWithoutHandover() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    assertThat(takenOver(person, id)).isEmpty();
    int number =
        JsonPath.read(body(preview(person, "abweichung.vera")), "$.entries[0].mandateNumber");
    storeDirectly(id, new Document("mandateNumber", number));

    MvcResult replaced =
        importFile(person, "abweichung.vera", "[" + decision("abweichung.vera", "REPLACE") + "]");

    assertThat(result(body(replaced), "abweichung.vera", "outcome")).isEqualTo("REPLACED");
    assertThat(takenOver(person, id)).containsExactly(true);
    // A change by hand keeps the mark until the closing.
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "100");
    assertThat(takenOver(person, id)).containsExactly(true);
    assertThat(closeFirst(person, id, null).getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * The mark of version 1 of a mandate of the old system.
   *
   * @param person the owner
   * @param id the mandate
   * @return {@code true} once, or nothing without the mark
   * @throws Exception if the request fails
   */
  private List<Boolean> takenOver(TrustedPerson person, String id) throws Exception {
    return JsonPath.read(body(get(person, "/api/mandates/" + id)), "$..takenOver");
  }

  /**
   * Closes version 1.
   *
   * @param person the owner
   * @param id the mandate
   * @param handover the handover, or null to leave it out
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult closeFirst(TrustedPerson person, String id, @Nullable String handover)
      throws Exception {
    String date = handover == null ? "" : ",\"documentsHandedOverOn\":\"" + handover + "\"";
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":" + versionOf(person, id) + date + "}");
  }

  /** A deviation of the total is named and the file is still taken over (FR-009). */
  @Test
  @DisplayName("Abweichung der Summe genannt, trotzdem übernommen")
  void deviation() throws Exception {
    TrustedPerson person = loggedIn();

    String previewBody = body(preview(person, "abweichung.vera"));
    assertThat(entry(previewBody, "abweichung.vera", "notes[*].code")).contains("TOTAL_DIFFERS");
    MvcResult result =
        importFile(person, "abweichung.vera", "[" + decision("abweichung.vera", "IMPORT") + "]");

    assertThat(result(body(result), "abweichung.vera", "outcome")).isEqualTo("IMPORTED");
  }

  /** A file without print needs „gültig ab“; without it the decision does not fit (FR-003). */
  @Test
  @DisplayName("ohne Ausdruck nur mit eingegebenem Datum")
  void validFromRequired() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult missing =
        importFile(
            person, "ohne-ausdruck.vera", "[" + decision("ohne-ausdruck.vera", "IMPORT") + "]");
    MvcResult notAllowed =
        importFile(
            person,
            "gueltig-2.vera",
            "[{\"entryId\":\""
                + id("gueltig-2.vera")
                + "\",\"action\":\"IMPORT\",\"validFrom\":\"2026-01-01\"}]");

    assertThat(missing.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(missing)).contains("REQUIRED");
    assertThat(notAllowed.getResponse().getStatus()).isEqualTo(422);
    assertThat(count("mandates", new Document())).isZero();
  }

  /** A decision for another file is refused: the file was changed since the preview (T-A11). */
  @Test
  @DisplayName("Entscheidung passt nicht zur Datei")
  void decisionForOtherFile() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result =
        importFile(person, "gueltig-2.vera", "[" + decision("gueltig-3.vera", "IMPORT") + "]");

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(result)).contains("NOT_FOUND");
    assertThat(count("mandates", new Document())).isZero();
  }

  /** Without letterhead or own details the import is locked like a creation (FR-014). */
  @Test
  @DisplayName("Sperre ohne Briefkopf und ohne Angaben der Vertrauensperson")
  void locks() throws Exception {
    TrustedPerson withoutDetails = loggedInWithoutDetails();
    MvcResult details = preview(withoutDetails, "gueltig-1.vera");
    assertThat(details.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(details)).contains("TRUSTED_PERSON_INCOMPLETE");

    TrustedPerson person = loggedIn();
    MongoTestSupport.removeLetterhead();
    MvcResult letterhead = preview(person, "gueltig-1.vera");
    assertThat(letterhead.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(letterhead)).contains("SETTINGS_INCOMPLETE");
  }

  /** Switched off, the import answers 403 and the status says so (US4, FR-001). */
  @Test
  @DisplayName("Import aus: 403 IMPORT_DISABLED, Status false")
  void disabled() throws Exception {
    TrustedPerson person = loggedIn();
    assertThat(body(get(person, "/api/legacy-import/status"))).contains("\"enabled\":true");
    switchImport(false);

    MvcResult result = preview(person, "gueltig-1.vera");

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(body(result)).contains("IMPORT_DISABLED");
    assertThat(body(get(person, "/api/legacy-import/status"))).contains("\"enabled\":false");
  }

  /**
   * 30 previews or imports per hour; the 31st is refused. The limit of ten creations a day does not
   * apply (FR-012, research R8).
   */
  @Test
  @DisplayName("31. Import der Stunde → 429; Grenze der Einzelanlage gilt nicht")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 10; i++) {
      createMandate(person);
    }
    MvcResult imported = importFile(person, "paket.zip", importAll());
    assertThat(result(body(imported), "gueltig-1.vera", "outcome")).isEqualTo("IMPORTED");
    for (int i = 1; i < 30; i++) {
      assertThat(preview(person, "gueltig-2.vera").getResponse().getStatus()).isEqualTo(200);
    }

    MvcResult refused = preview(person, "gueltig-2.vera");

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
  }

  /** A package rejected as a whole is answered with its reason and recorded (FR-012). */
  @Test
  @DisplayName("Paket abgelehnt: 422 PACKAGE_REJECTED mit Grund, Ereignis")
  void packageRejected() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = preview(person, "viele-eintraege.zip");

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(result)).contains("PACKAGE_REJECTED").contains("TOO_MANY_ENTRIES");
    assertThat(
            count(
                "security_events",
                new Document("type", "LEGACY_IMPORT_REJECTED")
                    .append("details.reason", "TOO_MANY_ENTRIES")))
        .isEqualTo(1);
  }

  /** A single file is taken over like a package with one file; another kind is refused (US2). */
  @Test
  @DisplayName("einzelne Datei; Datei anderer Art abgelehnt ohne Inhalte")
  void singleFile() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult single =
        importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]");
    String other = body(preview(person, "pdf-als.vera"));

    assertThat(result(body(single), "gueltig-2.vera", "outcome")).isEqualTo("IMPORTED");
    assertThat(entry(other, "pdf-als.vera", "status")).isEqualTo("REJECTED");
    assertThat(entry(other, "pdf-als.vera", "errors[0].code")).isEqualTo("FILE_UNREADABLE");
    assertThat(other).doesNotContain("PDF");
  }

  /** An own mandate without closed version may be replaced, logged as a change (US3, FR-010). */
  @Test
  @DisplayName("eigene offene Nummer: ersetzen überschreibt, Protokoll UPDATED")
  void replaceOwnOpen() throws Exception {
    TrustedPerson person = loggedIn();
    String first =
        body(
            importFile(
                person, "abweichung.vera", "[" + decision("abweichung.vera", "IMPORT") + "]"));
    String id = result(first, "abweichung.vera", "mandateId");
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "100");

    String preview = body(preview(person, "abweichung.vera"));
    assertThat(entry(preview, "abweichung.vera", "status")).isEqualTo("DUPLICATE_OWN_OPEN");
    MvcResult replaced =
        importFile(person, "abweichung.vera", "[" + decision("abweichung.vera", "REPLACE") + "]");

    assertThat(result(body(replaced), "abweichung.vera", "outcome")).isEqualTo("REPLACED");
    assertThat(result(body(replaced), "abweichung.vera", "mandateId")).isEqualTo(id);
    String mandate = body(get(person, "/api/mandates/" + id));
    assertThat((List<String>) JsonPath.read(mandate, "$.positions[*].title"))
        .doesNotContain("Testposition");
    assertThat(count("change_log", new Document("subjectId", id).append("action", "UPDATED")))
        .isGreaterThanOrEqualTo(2);
    assertThat(count("mandates", new Document())).isEqualTo(1);
  }

  /** A replacement that meets a concurrent change of the mandate waits for it (no 500). */
  @Test
  @DisplayName("gleichzeitige Änderung am Mandat: Ersetzen wartet statt mit 500 zu scheitern")
  void replacementWaitsForConcurrentChange() throws Exception {
    TrustedPerson person = loggedIn();
    String file = "abweichung.vera";
    String id =
        result(
            body(importFile(person, file, "[" + decision(file, "IMPORT") + "]")),
            file,
            "mandateId");
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "100");

    MvcResult replaced =
        SlowConcurrentWriter.during(
            "mandates",
            new Document("_id", id),
            () -> importFile(person, file, "[" + decision(file, "REPLACE") + "]"));

    assertThat(replaced.getResponse().getStatus()).isEqualTo(200);
    assertThat(result(body(replaced), file, "outcome")).isEqualTo("REPLACED");
  }

  /** An own mandate with a closed version may only be skipped (FR-010). */
  @Test
  @DisplayName("eigene abgeschlossene Nummer: nur überspringen, REPLACE → 422")
  void ownClosed() throws Exception {
    TrustedPerson person = loggedIn();
    String first =
        body(
            importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]"));
    closeFirst(person, result(first, "gueltig-2.vera", "mandateId"), null);

    String preview = body(preview(person, "gueltig-2.vera"));
    MvcResult replace =
        importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "REPLACE") + "]");
    MvcResult importAgain =
        importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]");

    assertThat(entry(preview, "gueltig-2.vera", "status")).isEqualTo("DUPLICATE_OWN_CLOSED");
    assertThat(replace.getResponse().getStatus()).isEqualTo(422);
    assertThat(result(body(importAgain), "gueltig-2.vera", "outcome")).isEqualTo("REJECTED");
    assertThat(count("mandates", new Document())).isEqualTo(1);
  }

  /**
   * The number of another trusted person rejects the file without telling anything about the other
   * mandate, which stays unchanged (FR-010, SC-005).
   */
  @Test
  @DisplayName("Nummer einer anderen Vertrauensperson: NUMBER_TAKEN ohne Angaben")
  void numberOfOther() throws Exception {
    TrustedPerson other = loggedIn();
    String taken =
        body(importFile(other, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]"));
    String otherId = result(taken, "gueltig-2.vera", "mandateId");
    long otherVersion = versionOf(other, otherId);
    TrustedPerson person = loggedIn();

    String preview = body(preview(person, "gueltig-2.vera"));
    MvcResult replace =
        importFile(person, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "REPLACE") + "]");

    assertThat(entry(preview, "gueltig-2.vera", "status")).isEqualTo("NUMBER_TAKEN");
    assertThat(preview).doesNotContain(otherId).doesNotContain(other.username());
    assertThat(replace.getResponse().getStatus()).isEqualTo(422);
    assertThat(versionOf(other, otherId)).isEqualTo(otherVersion);
  }

  /**
   * Without valid number the preview asks for an assigned one; an entered number is checked like
   * one of the file; „new number“ gives the next free one (FR-003, research R7).
   */
  @Test
  @DisplayName("ohne gültige Nummer: eingegebene Nummer geprüft oder neue Nummer")
  void withoutNumber() throws Exception {
    TrustedPerson other = loggedIn();
    importFile(other, "gueltig-2.vera", "[" + decision("gueltig-2.vera", "IMPORT") + "]");
    TrustedPerson person = loggedIn();
    String file = "ohne-nummer.vera";

    String taken =
        body(preview(person, file, "[{\"entryId\":\"" + id(file) + "\",\"mandateNumber\":90002}]"));
    String free =
        body(preview(person, file, "[{\"entryId\":\"" + id(file) + "\",\"mandateNumber\":90050}]"));
    MvcResult both =
        importFile(
            person,
            file,
            "[{\"entryId\":\""
                + id(file)
                + "\",\"action\":\"IMPORT\",\"mandateNumber\":90050,\"newNumber\":true}]");
    MvcResult none = importFile(person, file, "[" + decision(file, "IMPORT") + "]");
    MvcResult assigned =
        importFile(
            person,
            file,
            "[{\"entryId\":\"" + id(file) + "\",\"action\":\"IMPORT\",\"mandateNumber\":90050}]");

    assertThat(entry(taken, file, "status")).isEqualTo("NUMBER_TAKEN");
    assertThat(entry(free, file, "status")).isEqualTo("IMPORTABLE");
    assertThat(entry(free, file, "needsMandateNumber")).isEqualTo("true");
    assertThat(both.getResponse().getStatus()).isEqualTo(422);
    assertThat(none.getResponse().getStatus()).isEqualTo(422);
    String id = result(body(assigned), file, "mandateId");
    assertThat((Integer) JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.mandateNumber"))
        .isEqualTo(90050);
  }

  /** Two trusted persons take over the same number at the same time: only one succeeds. */
  @Test
  @DisplayName("gleichzeitige Übernahme derselben Nummer: nur eine gelingt")
  void concurrent() throws Exception {
    TrustedPerson first = loggedIn();
    TrustedPerson second = loggedIn();
    String decisions = "[" + decision("gueltig-3.vera", "IMPORT") + "]";
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      List<Callable<String>> calls = new ArrayList<>();
      for (TrustedPerson person : List.of(first, second)) {
        calls.add(() ->
            result(
                body(importFile(person, "gueltig-3.vera", decisions)),
                "gueltig-3.vera",
                "outcome"));
      }
      List<String> outcomes = new ArrayList<>();
      for (Future<String> outcome : pool.invokeAll(calls)) {
        outcomes.add(outcome.get());
      }
      assertThat(outcomes).containsExactlyInAnyOrder("IMPORTED", "REJECTED");
    } finally {
      pool.shutdownNow();
    }
    assertThat(count("mandates", new Document("mandateNumber", 90003))).isEqualTo(1);
  }

  /**
   * Names, addresses, notes and file names of the files appear neither in the log, nor in security
   * events, errors or other collections; the mandates hold them only encrypted (FR-004, FR-013).
   *
   * @param output the captured technical log
   */
  @Test
  @DisplayName("Markerwerte und Dateinamen nicht in Log, Ereignissen, Fehlern und Datenbank")
  void noContentsOutside(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    List<String> outside = new ArrayList<>();
    outside.add(body(importFile(person, "paket.zip", importAll())));
    outside.add(
        body(
            importFile(
                person, "gueltig-2.vera", "[" + decision("gueltig-3.vera", "IMPORT") + "]")));
    outside.add(body(preview(person, "viele-eintraege.zip")));
    for (String collection : mongo.getCollectionNames()) {
      try {
        for (Document document : mongo.getCollection(collection).find()) {
          outside.add(document.toJson());
        }
      } catch (com.mongodb.MongoQueryException notReadable) {
        // Collections the role of the application may not read hold nothing of the import.
      }
    }
    outside.add(output.getAll());

    for (String marker :
        List.of(
            "Hof Testmann",
            "Testweg",
            "Hofhund",
            "Kuhstall alt",
            "Oldtimer-Schlepper",
            "DE12500105170648489890",
            "gueltig-1.vera",
            "Backup VERA Test",
            LegacyTestFiles.TEST_KEY)) {
      assertThat(outside).as(marker).noneMatch(text -> text.contains(marker));
    }
  }
}
