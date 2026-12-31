package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.TransferRequests;
import de.vera.next.mandate.internal.document.QrCodes;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Marker values in every mandate field appear nowhere outside the intended answers (tasks.md T107;
 * SC-008; FR-031; research R11).
 *
 * <p>Searched are the technical logs, the security events, the change log outside its encrypted
 * values, every error answer, every header and every link.
 */
@ExtendWith(OutputCaptureExtension.class)
class MarkerValueLeakIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @MockitoSpyBean private SecurityEventLog events;

  /** Text markers, one per text field. */
  private static final List<String> MARKERS =
      List.of(
          "MarkerName7q",
          "marker.mail7q@example.org",
          "MarkerStraße7q",
          // "/" never occurs in random Base64url IDs, so the marker cannot match one by chance.
          "Haus7q/Marker",
          "MarkerOrt7q",
          "MarkerInhaber7q",
          "MarkerOeffentlich7q",
          "MarkerIntern7q",
          "MarkerGeaendert7q",
          "MarkerFirma7q",
          "MarkerVorname7q");

  /** Digits only allowed in these fields, so the markers are rare digit sequences. */
  private static final List<String> DIGIT_MARKERS = List.of("08973456127", "01739876543", "97341");

  /** A valid IBAN used nowhere else in the tests. */
  private static final String IBAN = "GB82WEST12345698765432";

  /**
   * Input with a marker in every field.
   *
   * @param name the name marker
   * @param iban the IBAN
   * @return the input
   */
  private static MandateInput marked(String name, String iban) {
    return new MandateInput(
        new PolicyholderInput(
            MARKERS.get(9),
            MARKERS.get(10),
            name,
            new ContactInput(DIGIT_MARKERS.get(0), DIGIT_MARKERS.get(1), MARKERS.get(1))),
        new AddressInput(MARKERS.get(2), MARKERS.get(3), DIGIT_MARKERS.get(2), MARKERS.get(4)),
        true,
        new BankAccountInput(MARKERS.get(5), iban),
        "2026-01-01",
        "2010-05-01",
        MARKERS.get(6),
        MARKERS.get(7),
        true,
        MandateTestData.sums("0", "0", "0", "0", "0", "0", "777001.11", "0", "0"));
  }

  /**
   * Text of all headers of an answer.
   *
   * @param result the result
   * @return the headers
   */
  private static String headers(MvcResult result) {
    StringBuilder text = new StringBuilder();
    for (String name : result.getResponse().getHeaderNames()) {
      text.append(name).append(": ").append(result.getResponse().getHeaders(name)).append('\n');
    }
    return text.toString();
  }

  /**
   * 024: names, addresses and notes of a file of the old system appear neither in the log nor in
   * security events, error answers or headers of preview and import; the preview itself shows them
   * to the trusted person only.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("024: Markerwerte einer Importdatei in keinem Log, Ereignis, Fehler oder Header")
  void legacyMarkersNowhere(CapturedOutput output) throws Exception {
    mongo
        .getCollection("organisation")
        .insertOne(
            new org.bson.Document("_id", "legacy_import")
                .append("enabled", true)
                .append("version", 1L));
    TrustedPerson a = loggedIn();
    byte[] file = de.vera.next.mandate.internal.legacy.LegacyTestFiles.read("gueltig-1.vera");
    String entryId = de.vera.next.mandate.internal.legacy.LegacyPackageReader.sha256(file);
    List<String> outside = new ArrayList<>();

    MvcResult preview =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(
                        "/api/legacy-import/preview")
                    .file(
                        new org.springframework.mock.web.MockMultipartFile(
                            "file", "gueltig-1.vera", null, file)));
    assertThat(body(preview)).contains("Hof Testmann");
    outside.add(headers(preview));
    MvcResult imported =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(
                        "/api/legacy-import")
                    .file(
                        new org.springframework.mock.web.MockMultipartFile(
                            "file", "gueltig-1.vera", null, file))
                    .file(
                        new org.springframework.mock.web.MockMultipartFile(
                            "decisions",
                            "",
                            MediaType.APPLICATION_JSON_VALUE,
                            ("[{\"entryId\":\"" + entryId + "\",\"action\":\"REPLACE\"}]")
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8))));
    assertThat(imported.getResponse().getStatus()).isEqualTo(422);
    outside.add(body(imported) + headers(imported));
    for (org.bson.Document event : mongo.getCollection("security_events").find()) {
      outside.add(event.toJson());
    }
    outside.add(output.getAll());

    for (String marker : List.of("Hof Testmann", "Testweg", "Hofhund", "Kuhstall", "gueltig-1")) {
      assertThat(outside).as(marker).noneMatch(text -> text.contains(marker));
    }
  }

  /**
   * 030 FR-015, FR-023, FR-024: the content of a letter leaves VERA only as body of its own
   * download; neither it nor a rejected file appears in any collection, event, log or header.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("030: Inhalt eines Schreibens in keinem Log, Ereignis, Dokument oder Header")
  void letterMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    postJson(
        a,
        "/api/mandates/" + id + "/termination",
        "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}");
    String path = "/api/mandates/" + id + "/terminations/1/letters/termination";
    byte[] pdf = de.vera.next.mandate.internal.LetterTestFiles.pdf(1, MARKERS.get(0));
    byte[] damaged =
        ("%PDF-1.7 " + MARKERS.get(8)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    List<String> outside = new ArrayList<>();

    for (boolean valid : List.of(false, true)) {
      MvcResult stored =
          a.browser()
              .send(
                  put(path)
                      .param("version", "1")
                      .contentType(MediaType.APPLICATION_PDF)
                      .content(valid ? pdf : damaged));
      assertThat(stored.getResponse().getStatus()).isEqualTo(valid ? 200 : 422);
      outside.add(body(stored) + headers(stored));
    }
    MvcResult opened = get(a, path);
    assertThat(opened.getResponse().getContentAsByteArray()).isEqualTo(pdf);
    outside.add(headers(opened));
    for (String collection :
        List.of("security_events", "change_log", "mandates", "mandate_letters", "usage_limits")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
        for (Object value : document.values()) {
          if (value instanceof org.bson.types.Binary bytes) {
            outside.add(new String(bytes.getData(), java.nio.charset.StandardCharsets.ISO_8859_1));
          }
        }
      }
    }
    outside.add(output.getAll());

    for (String marker : List.of(MARKERS.get(0), MARKERS.get(8), "%PDF")) {
      assertThat(outside).as(marker).noneMatch(text -> text.contains(marker));
    }
  }

  /**
   * 044 FR-008, FR-034, FR-037: content, label and file name of a signed document appear in no
   * event, log, header or stored text, also not after a rejected storage.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("044: Inhalt, Bezeichnung und Dateiname eines Dokuments nirgends im Klartext")
  void signedDocumentMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    String path = "/api/mandates/" + createMandate(a) + "/documents";
    byte[] pdf = de.vera.next.mandate.internal.LetterTestFiles.pdf(1, MARKERS.get(0));
    String details = "{\"kind\":\"OTHER\",\"label\":\"" + MARKERS.get(8) + "\"}";
    List<String> outside = new ArrayList<>();

    MvcResult refused =
        a.browser()
            .send(
                de.vera.next.mandate.SignedDocumentRequests.store(
                    path, details, new byte[] {1, 2, 3}));
    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    outside.add(body(refused) + headers(refused));
    MvcResult stored =
        a.browser().send(de.vera.next.mandate.SignedDocumentRequests.store(path, details, pdf));
    assertThat(stored.getResponse().getStatus()).isEqualTo(201);
    outside.add(headers(stored));
    String id = com.jayway.jsonpath.JsonPath.read(body(stored), "$.id");
    MvcResult opened = get(a, path + "/" + id);
    assertThat(opened.getResponse().getContentAsByteArray()).isEqualTo(pdf);
    outside.add(headers(opened));
    for (String collection :
        List.of("security_events", "change_log", "mandates", "signed_documents", "usage_limits")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
        for (Object value : document.values()) {
          if (value instanceof org.bson.types.Binary bytes) {
            outside.add(new String(bytes.getData(), java.nio.charset.StandardCharsets.ISO_8859_1));
          }
        }
      }
    }
    outside.add(output.getAll());

    for (String marker : List.of(MARKERS.get(0), MARKERS.get(8), "%PDF", "geheimer-name")) {
      assertThat(outside).as(marker).noneMatch(text -> text.contains(marker));
    }
  }

  /**
   * 025 FR-015, FR-016: values of drafts appear nowhere outside the answer to their own account,
   * also not after rejected saves, foreign accesses and the deletion.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("025: Markerwerte aus Entwürfen in keinem Log, Ereignis, Fehler oder Dokument")
  void draftMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    List<String> outside = new ArrayList<>();
    String values =
        "{\"lastName\":\""
            + MARKERS.get(0)
            + "\",\"iban\":\""
            + IBAN
            + "\",\"publicNote\":\""
            + MARKERS.get(6)
            + "\"}";

    MvcResult saved =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/drafts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"form\":\"MANDATE_EDIT\",\"mandateId\":\""
                            + id
                            + "\",\"baseVersion\":0,\"values\":"
                            + values
                            + "}"));
    assertThat(saved.getResponse().getStatus()).isEqualTo(200);
    String draft = com.jayway.jsonpath.JsonPath.read(body(saved), "$.id");
    outside.add(body(saved) + headers(saved));
    MvcResult rejected =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/drafts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"form\":\"MANDATE_EDIT\",\"mandateId\":\""
                            + id
                            + "\",\"baseVersion\":0,\"values\":{\""
                            + MARKERS.get(8)
                            + "\":\""
                            + MARKERS.get(8)
                            + "\",\"lastName\":\""
                            + "x".repeat(201)
                            + MARKERS.get(1)
                            + "\"}}"));
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    outside.add(body(rejected) + headers(rejected));
    MvcResult foreign = get(b, "/api/drafts/" + draft);
    outside.add(body(foreign) + headers(foreign));
    outside.add(body(get(a, "/api/drafts")));

    for (Document event : mongo.getCollection("security_events").find()) {
      outside.add(event.toJson());
    }
    for (Document stored : mongo.getCollection("mandate_drafts").find()) {
      outside.add(stored.toJson());
    }
    for (Document entry : mongo.getCollection("change_log").find()) {
      outside.add(entry.toJson());
    }
    outside.add(output.getAll());

    String everything = String.join("\n", outside);
    for (String marker : List.of(MARKERS.get(0), MARKERS.get(1), MARKERS.get(6), MARKERS.get(8))) {
      assertThat(everything).as(marker).doesNotContain(marker);
    }
    assertThat(everything).doesNotContain(IBAN);
  }

  /**
   * 040 FR-014, SC-006: the note of a review leaves only encrypted in the change log, also not
   * after refused requests; list and hint show no note.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("040: Vermerk der Überprüfung in keinem Log, Ereignis, Fehler oder Header")
  void reviewMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createClosedMandate(a);
    closedAt(id, "2020-01-01T09:00:00Z");
    String path = "/api/mandates/" + id + "/review";
    String note = "MarkerVermerk4k";
    String common = "{\"version\":1,\"confirmed\":true,\"note\":\"";
    List<String> outside = new ArrayList<>();

    for (String refused :
        List.of(
            common + note.repeat(50) + "\"}",
            common + note.repeat(500) + "\"}",
            common + note + "\\u0000\"}",
            common + note + "\",\"" + note + "\":1}")) {
      MvcResult result = postJson(a, path, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    MvcResult foreign = postJson(b, path, common + note + "\"}");
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    outside.add(body(foreign) + headers(foreign));
    outside.add(body(get(a, "/api/mandates/reviews")));
    MvcResult reviewed = postJson(a, path, common + note + "\"}");
    assertThat(reviewed.getResponse().getStatus()).isEqualTo(200);
    outside.add(body(reviewed) + headers(reviewed));
    outside.add(body(get(a, path)));
    for (String collection : List.of("security_events", "change_log", "usage_limits", "mandates")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(note);
  }

  /**
   * 046 FR-018, T-G10: neither the name of the member nor the text of a query or its answer appears
   * in logs, events, notices, headers or refusals; the stored texts are encrypted.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("046: Name, Rückfrage und Antwort in keinem Log, Ereignis, Fehler oder Header")
  void officeMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson owner = loggedIn();
    TrustedPerson office = loggedIn();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", office.id().value()),
            new Document("$set", new Document("roles", List.of("OFFICE_MANAGER"))));
    String mandate = createClosedMandate(owner, marked("MarkerMeldung9x", IBAN));
    String question = "MarkerRueckfrage5q";
    String answer = "MarkerAntwort8w";
    List<String> outside = new ArrayList<>();

    MvcResult list = get(office, "/api/office/notices?status=OPEN&page=0");
    String notice = "/api/office/notices/" + JsonPath.read(body(list), "$.items[0].id");
    assertThat(body(list)).contains("MarkerMeldung9x").doesNotContain(mandate);
    outside.add(headers(list) + headers(get(office, notice)));
    outside.add(headers(get(office, notice + "/certificate")));
    outside.addAll(refusedTexts(office, notice + "/queries", question));
    outside.add(headers(postJson(office, notice + "/queries", "{\"text\":\"" + question + "\"}")));
    MvcResult asked = get(owner, "/api/mandates/" + mandate + "/queries");
    assertThat(body(asked)).contains(question);
    String path =
        "/api/mandates/"
            + mandate
            + "/queries/"
            + JsonPath.read(body(asked), "$.queries[0].id")
            + "/answer";
    outside.addAll(refusedTexts(owner, path, answer));
    MvcResult answered = postJson(owner, path, "{\"text\":\"" + answer + "\"}");
    assertThat(body(answered)).contains(answer);
    outside.add(headers(asked) + headers(answered));
    outside.add(headers(get(owner, "/api/mandates/queries")));
    for (String collection :
        List.of(
            "security_events",
            "change_log",
            "usage_limits",
            "mandates",
            "office_notices",
            "mandate_queries")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain("MarkerMeldung9x", question, answer);
  }

  /**
   * 047 FR-019, T-P7: neither the signature of a check code, an old check code nor the total and
   * the name behind it appears in logs, events, counters or refusals.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("047: Prüfcode, Summe und Name in keinem Log, Ereignis, Zähler oder Fehler")
  void checkMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson owner = loggedIn();
    TrustedPerson office = loggedIn();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", office.id().value()),
            new Document("$set", new Document("roles", List.of("OFFICE_CLERK"))));
    String mandate = createClosedMandate(owner, marked("MarkerPruefung9x", IBAN));
    String link =
        QrCodes.read(
            get(owner, "/api/mandates/" + mandate + "/versions/1/document")
                .getResponse()
                .getContentAsByteArray(),
            1);
    String code = link.substring(link.indexOf('#') + 1);
    String signature = code.substring(code.lastIndexOf('.') + 1);
    String forged = "0F1E2D3C4B5A69788796A5B4C3D2E1F0";
    String legacyCode = "0A1B2C3D4E5F60718293";
    List<String> outside = new ArrayList<>();

    MvcResult genuine = postJson(office, "/api/office/checks", "{\"code\":\"" + code + "\"}");
    assertThat(body(genuine)).contains("MarkerPruefung9x").doesNotContain(signature, mandate);
    outside.add(headers(genuine));
    for (String refused :
        List.of(code.replace(signature, forged), code + "0", "https://example.org/" + code)) {
      MvcResult answer = postJson(office, "/api/office/checks", "{\"code\":\"" + refused + "\"}");
      outside.add(headers(answer) + body(answer));
    }
    for (String positions : List.of("37", "0")) {
      MvcResult answer =
          postJson(
              office,
              "/api/office/legacy-checks",
              "{\"totalSum\":987654321,\"positionCount\":%s,\"code\":\"%s\"}"
                  .formatted(positions, legacyCode));
      outside.add(headers(answer) + body(answer));
    }
    for (String collection : List.of("security_events", "change_log", "usage_limits")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside))
        .contains("OFFICE_CERTIFICATE_CHECKED")
        .doesNotContain("MarkerPruefung9x", signature, forged, legacyCode, "987654321");
  }

  /**
   * 048: the title of a free position, a proposal, its reason and the amounts appear only in the
   * answers meant for them; titles besides in the collection of the proposals.
   *
   * @param output the logs
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("048: Titel, Betrag und Begründung in keinem Log, Ereignis, Fehler oder Header")
  void otherPositionMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson owner = loggedIn();
    TrustedPerson office = loggedIn();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", office.id().value()),
            new Document("$set", new Document("roles", List.of("OFFICE_MANAGER"))));
    String mandate = createMandate(owner);
    String title = "MarkerSonstiges4x";
    String reason = "MarkerBegruendung6z";
    String amount = "777050";
    String positions = "/api/mandates/" + mandate + "/positions";
    String position =
        "{\"version\":%d,\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"livestock\",\"title\":\"%s\","
            + "\"amount\":\"%s\",\"quantity\":\"1\",\"proposeTemplate\":true%s}}";
    long version = versionOf(owner, mandate);
    List<String> outside = new ArrayList<>();

    MvcResult refused =
        postJson(
            owner, positions, position.formatted(version, title, amount, ",\"" + title + "\":1"));
    assertThat(refused.getResponse().getStatus()).isBetween(400, 422);
    outside.add(body(refused) + headers(refused));
    MvcResult added = postJson(owner, positions, position.formatted(version, title, amount, ""));
    assertThat(added.getResponse().getStatus()).isEqualTo(200);
    MvcResult proposals = get(office, "/api/office/position-proposals?status=OPEN&page=0");
    assertThat(body(proposals)).contains(title).doesNotContain(mandate, amount);
    List<String> ids = JsonPath.read(body(proposals), "$.items[?(@.title=='" + title + "')].id");
    MvcResult evaluated = get(office, "/api/office/other-positions?assigned=false");
    assertThat(body(evaluated)).contains(title, amount).doesNotContain(mandate);
    outside.add(headers(added) + headers(proposals) + headers(evaluated));
    String key = title.toLowerCase(Locale.ROOT);
    MvcResult unknown =
        postJson(
            office,
            "/api/office/other-positions/assignments",
            "{\"rows\":[{\"insuredSum\":\"livestock\",\"key\":\"%s\"}],\"templateId\":\"%s\"}"
                .formatted(key, "A".repeat(22)));
    assertThat(unknown.getResponse().getStatus()).isEqualTo(422);
    outside.add(body(unknown) + headers(unknown));
    String rejection = "/api/office/position-proposals/" + ids.getFirst() + "/rejection";
    for (String text : List.of(reason.repeat(100), reason + "\\u0000")) {
      MvcResult result = postJson(office, rejection, "{\"reason\":\"" + text + "\"}");
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    MvcResult rejected = postJson(office, rejection, "{\"reason\":\"" + reason + "\"}");
    assertThat(rejected.getResponse().getStatus()).isBetween(200, 204);
    MvcResult own = get(owner, "/api/position-proposals");
    assertThat(body(own)).contains(title, reason);
    outside.add(headers(rejected) + headers(own));
    for (String collection :
        List.of(
            "security_events",
            "change_log",
            "usage_limits",
            "mandates",
            "position_assignments",
            "position_template_history")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(title, key, reason, amount);
  }

  /**
   * 049 FR-008, FR-022, SC-006: a transfer names mandates by number only. The policyholder leaves
   * in the choice of the giver, and to the new person only after the acceptance.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("049: Name in keiner Übergabe, keinem Log, Ereignis, Fehler oder Header")
  void transferMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson giver = loggedIn();
    TrustedPerson receiver = loggedIn();
    TrustedPerson admin = loggedIn();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", admin.id().value()),
            new Document("$set", new Document("roles", List.of("ADMINISTRATOR"))));
    String marker = "MarkerUebergabe3k";
    String mandate = createClosedMandate(giver, marked(marker, IBAN));
    String own = "/api/mandates/transfers";
    List<String> outside = new ArrayList<>();

    MvcResult candidates = get(giver, own + "/candidates");
    assertThat(body(candidates)).contains(marker);
    outside.add(headers(candidates));
    String transfer = TransferRequests.offered(giver, receiver, mandate);
    outside.add(everything(get(receiver, own)) + everything(get(receiver, own + "/count")));
    outside.add(everything(get(receiver, "/api/mandates/" + mandate)));
    TransferRequests.lock(mongo, giver, Instant.now());
    outside.add(everything(get(admin, "/api/absence-transfers")));
    MvcResult absent = get(admin, "/api/absence-transfers/candidates?from=" + giver.id().value());
    assertThat(absent.getResponse().getStatus()).isEqualTo(200);
    outside.add(everything(absent));
    outside.add(everything(TransferRequests.decide(receiver, transfer, "acceptance")));
    outside.add(everything(get(receiver, own)));
    assertThat(body(get(receiver, "/api/mandates/" + mandate))).contains(marker);
    for (String collection :
        List.of(
            "mandate_transfers",
            "office_notices",
            "security_events",
            "change_log",
            "usage_limits",
            "mandates")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(marker, IBAN);
  }

  /**
   * 050 FR-017, SC-006, T-Q6: neither subject nor texts of a question appear in logs, events,
   * counters, headers or refusals; they are stored encrypted.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("050: Betreff und Beiträge in keinem Log, Ereignis, Zähler, Fehler oder Header")
  void questionMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson office = loggedIn();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", office.id().value()),
            new Document("$set", new Document("roles", List.of("OFFICE_MANAGER"))));
    String subject = "MarkerBetreff2h";
    String text = "MarkerFrage6j";
    String answer = "MarkerAntwort4p";
    String own = "/api/questions";
    List<String> outside = new ArrayList<>();

    outside.addAll(refusedTexts(person, own, text));
    MvcResult asked =
        postJson(person, own, "{\"subject\":\"" + subject + "\",\"text\":\"" + text + "\"}");
    assertThat(body(asked)).contains(subject, text);
    String id = JsonPath.read(body(asked), "$.question.id");
    String all = "/api/office/questions";
    MvcResult opened = get(office, all + "/" + id);
    assertThat(body(opened)).contains(subject, text);
    outside.add(headers(asked) + headers(opened) + headers(get(office, all)));
    outside.addAll(refusedTexts(office, all + "/" + id + "/entries", answer));
    String entry = "{\"text\":\"" + answer + "\",\"seenEntries\":1}";
    outside.add(headers(postJson(office, all + "/" + id + "/entries", entry)));
    outside.add(everything(postJson(office, all + "/" + id + "/entries", entry)));
    outside.add(everything(get(person, own + "/count")));
    assertThat(body(get(person, own + "/" + id))).contains(answer);
    for (String collection :
        List.of("office_questions", "security_events", "change_log", "usage_limits")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(subject, text, answer);
  }

  /**
   * Body and headers of an answer.
   *
   * @param result the answer
   * @return both as one text
   * @throws Exception if the body cannot be read
   */
  private static String everything(MvcResult result) throws Exception {
    return body(result) + headers(result);
  }

  /**
   * Sends a text in refused forms: too long, far too long, with a control character, with an
   * unknown field.
   *
   * @param person who sends
   * @param path the path
   * @param text the text
   * @return bodies and headers of the refusals
   * @throws Exception if a request fails
   */
  private List<String> refusedTexts(TrustedPerson person, String path, String text)
      throws Exception {
    List<String> answers = new ArrayList<>();
    for (String refused :
        List.of(
            "{\"text\":\"" + text.repeat(200) + "\"}",
            "{\"text\":\"" + text.repeat(1_000) + "\"}",
            "{\"text\":\"" + text + "\\u0000\"}",
            "{\"text\":\"" + text + "\",\"" + text + "\":1}")) {
      MvcResult result = postJson(person, path, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      answers.add(body(result) + headers(result));
    }
    return answers;
  }

  /**
   * 039 FR-007, SC-005: date and reason of a correction leave only in the body of the mandate and
   * encrypted in the change log, also not after refused corrections.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("039: Datum und Begründung in keinem Log, Ereignis, Fehler oder Header")
  void correctionMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createHandedOver(a, "2026-11-20");
    String path = "/api/mandates/" + id + "/handover/correction";
    String reason = "MarkerGrund7q";
    List<String> outside = new ArrayList<>();
    String common = "\"version\":1,\"confirmed\":true,\"documentsHandedOverOn\":";

    for (String refused :
        List.of(
            "{" + common + "\"2026-11-07\",\"reason\":\"" + reason + "\"}",
            "{" + common + "\"2026-11-7\",\"reason\":\"" + reason + "\"}",
            "{" + common + "\"2026-11-13\",\"reason\":\"" + reason.repeat(50) + "\"}",
            "{" + common + "\"2026-11-13\",\"reason\":\"" + reason + "\\u0000\"}",
            "{" + common + "\"2026-11-13\",\"" + reason + "\":\"" + reason + "\"}")) {
      MvcResult result = postJson(a, path, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    String valid = "{" + common + "\"2026-11-13\",\"reason\":\"" + reason + "\"}";
    MvcResult foreign = postJson(b, path, valid);
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    outside.add(body(foreign) + headers(foreign));
    MvcResult corrected = postJson(a, path, valid);
    assertThat(corrected.getResponse().getStatus()).isEqualTo(200);
    outside.add(headers(corrected));
    assertThat(body(corrected)).contains("2026-11-13").doesNotContain(reason);
    MvcResult stale = postJson(a, path, valid);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    outside.add(body(stale) + headers(stale));
    for (String collection : List.of("security_events", "change_log", "usage_limits")) {
      for (Document document : mongo.getCollection(collection).find()) {
        outside.add(document.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside))
        .doesNotContain(reason)
        .doesNotContain("2026-11-13")
        .doesNotContain("2026-11-7")
        .doesNotContain("2026-11-07");
  }

  /**
   * 042 FR-021: the data of the new policyholder, reason and dates leave only in the body of the
   * mandate and encrypted in the change log, also not after refused changes.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("042: Angaben des neuen Versicherungsnehmers in keinem Log, Ereignis oder Fehler")
  void policyholderChangeMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createHandedOver(a, "2026-11-20");
    List<String> outside = new ArrayList<>();
    ObjectNode future = MandateTestData.policyholderChange(1, "INHERITANCE", "2027-02-13");
    ObjectNode iban = MandateTestData.policyholderChange(1, "INHERITANCE", "2026-11-13");
    iban.withObject("bankAccount").put("iban", "DE70120300000000707071");
    ObjectNode unknown = MandateTestData.policyholderChange(1, "INHERITANCE", "2026-11-13");
    unknown.put(MandateTestData.NEW_NAME, MandateTestData.NEW_NAME);
    for (ObjectNode refused : List.of(future, iban, unknown)) {
      MvcResult result = changePolicyholder(a, id, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    ObjectNode valid = MandateTestData.policyholderChange(1, "INHERITANCE", "2026-11-13");
    MvcResult foreign = changePolicyholder(b, id, valid);
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    outside.add(body(foreign) + headers(foreign));
    MvcResult changed = changePolicyholder(a, id, valid);
    assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);
    outside.add(headers(changed));
    assertThat(body(changed)).contains(MandateTestData.NEW_NAME);
    MvcResult stale = changePolicyholder(a, id, valid);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    outside.add(body(stale) + headers(stale));
    outside.addAll(everythingStored());
    outside.add(output.getAll());

    assertThat(String.join("\n", outside))
        .doesNotContain(MandateTestData.NEW_NAME)
        .doesNotContain("Nachfolgerweg")
        .doesNotContain(MandateTestData.NEW_IBAN)
        .doesNotContain("INHERITANCE")
        .doesNotContain("2027-02-13")
        .doesNotContain("2026-11-13");
  }

  /**
   * 045 FR-020: days and insurance certificate leave only in the bodies of mandate and versions,
   * also not when setting to 0,00 € is refused or a revocation brings the certificate back.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("045: Tag und Versicherungsschein beim Setzen auf 0 € in keinem Log oder Fehler")
  void zeroVersionMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createClosedMandate(a);
    String zero = "/api/mandates/" + id + "/zero-version";
    String body = "{\"version\":%d,\"confirmed\":true,\"validFrom\":\"%s\"}";
    List<String> outside = new ArrayList<>();
    MvcResult early = postJson(a, zero, body.formatted(versionOf(a, id), "2027-01-13"));
    assertThat(early.getResponse().getStatus()).isEqualTo(409);
    MvcResult termination =
        postJson(
            a,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + versionOf(a, id)
                + ",\"confirmed\":true,\"kind\":\"ORDINARY\","
                + "\"receivedOn\":\"2026-11-20\",\"archivesImmediately\":false}");
    assertThat(termination.getResponse().getStatus()).as(body(termination)).isEqualTo(200);
    MvcResult late = postJson(a, zero, body.formatted(versionOf(a, id), "2099-07-13"));
    assertThat(late.getResponse().getStatus()).isEqualTo(422);
    MvcResult malformed = postJson(a, zero, body.formatted(versionOf(a, id), "Unfug-0815"));
    assertThat(malformed.getResponse().getStatus()).isEqualTo(400);
    MvcResult foreign = postJson(b, zero, body.formatted(1, "2027-01-13"));
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    for (MvcResult refused : List.of(early, late, malformed, foreign)) {
      outside.add(body(refused) + headers(refused));
    }
    MvcResult done = postJson(a, zero, body.formatted(versionOf(a, id), "2027-01-15"));
    assertThat(done.getResponse().getStatus()).as(body(done)).isEqualTo(200);
    outside.add(headers(done));
    MvcResult revoked =
        postJson(
            a,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":" + versionOf(a, id) + ",\"receivedOn\":\"2026-11-29\"}");
    assertThat(revoked.getResponse().getStatus()).as(body(revoked)).isEqualTo(200);
    outside.add(headers(revoked));
    outside.addAll(everythingStored());
    outside.add(output.getAll());

    assertThat(String.join("\n", outside))
        .doesNotContain("2027-01-13")
        .doesNotContain("2099-07-13")
        .doesNotContain("Unfug-0815")
        .doesNotContain(MandateTestData.NAME)
        .doesNotContain("Testposition");
  }

  /**
   * 026 FR-016, FR-018, SC-005: neither the term nor the hits of a search appear outside the
   * answer, also not after refused searches, foreign mandates, the limit and an unreadable mandate;
   * the search changes no mandate and stores only counter and event.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("026: Suchbegriff und Treffer in keinem Log, Ereignis, Fehler oder Dokument")
  void searchMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    String path = "/api/mandates/position-search";
    String term = "MarkerSuche7q";
    MvcResult added =
        postJson(
            a,
            "/api/mandates/" + id + "/positions",
            "{\"version\":0,\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"deadStock\","
                + "\"title\":\""
                + term
                + "\",\"internalNote\":\"MarkerIntern7q\",\"amount\":\"5.00\","
                + "\"quantity\":\"1\"}}");
    assertThat(added.getResponse().getStatus()).isEqualTo(200);
    Document mandateBefore = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    java.util.Set<String> collections = mongo.getCollectionNames();
    List<String> outside = new ArrayList<>();

    MvcResult found = postJson(a, path, "{\"query\":\"" + term + "\"}");
    assertThat(body(found)).contains(term);
    outside.add(headers(found));
    MvcResult internal = postJson(a, path, "{\"query\":\"MarkerIntern7q\"}");
    assertThat((Integer) JsonPath.read(body(internal), "$.total")).isEqualTo(1);
    outside.add(body(internal).replace(term, "") + headers(internal));
    for (String refused :
        List.of(
            "{\"query\":\"" + term + "\\u0000\"}",
            "{\"query\":\"" + term.repeat(20) + "\"}",
            "{\"query\":\"" + term + "\",\"" + term + "\":1}",
            "{\"query\":\"" + term + "\",\"mandateId\":\"" + term + "\"}")) {
      MvcResult result = postJson(a, path, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    MvcResult foreign =
        postJson(b, path, "{\"query\":\"" + term + "\",\"mandateId\":\"" + id + "\"}");
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    outside.add(body(foreign) + headers(foreign));
    assertThat(mongo.getCollection("mandates").find(new Document("_id", id)).first())
        .isEqualTo(mandateBefore);
    assertThat(mongo.getCollectionNames()).isEqualTo(collections);

    storeDirectly(id, new Document("content", new org.bson.types.Binary(new byte[64])));
    outside.add(body(postJson(a, path, "{\"query\":\"" + term + "\"}")));
    MvcResult limited = found;
    for (int i = 0; i < 60; i++) {
      limited = postJson(a, path, "{\"query\":\"" + term + "\"}");
    }
    assertThat(limited.getResponse().getStatus()).isEqualTo(429);
    outside.add(body(limited) + headers(limited));
    outside.addAll(everythingStored());
    outside.add(output.getAll());

    String everything = String.join("\n", outside);
    assertThat(everything).doesNotContain(term).doesNotContain("MarkerIntern7q");
  }

  /**
   * 028 FR-017, SC-006: neither the term nor the names of the list appear outside the answer, also
   * not after refused requests, an unreadable mandate and the limit.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("028: Begriff und Namen der Liste in keinem Log, Ereignis, Fehler oder Dokument")
  void listMarkersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult created =
        postJson(
            person,
            "/api/mandates",
            MandateTestData.json(
                MandateTestData.createBody(UUID.randomUUID(), marked(MARKERS.get(0), IBAN))));
    String id = JsonPath.read(body(created), "$.id");
    String path = "/api/mandates/list";
    List<String> outside = new ArrayList<>();
    // Company, first name and last name.
    List<String> names = List.of(MARKERS.get(9), MARKERS.get(10), MARKERS.get(0));
    for (String name : names) {
      MvcResult found = postJson(person, path, "{\"query\":\"" + name + "\"}");
      assertThat((Integer) JsonPath.read(body(found), "$.totalItems")).as(name).isEqualTo(1);
      outside.add(headers(found));
    }

    String term = "MarkerListe7q";
    for (String refused :
        List.of(
            "{\"query\":\"" + term + "\\u0000\"}",
            "{\"query\":\"" + term.repeat(20) + "\"}",
            "{\"query\":\"" + term + "\",\"" + term + "\":1}",
            "{\"query\":\"" + term + "\",\"status\":\"" + term + "\"}",
            "{\"query\":\"" + term)) {
      MvcResult result = postJson(person, path, refused);
      assertThat(result.getResponse().getStatus()).isBetween(400, 422);
      outside.add(body(result) + headers(result));
    }
    storeDirectly(id, new Document("content", new org.bson.types.Binary(new byte[64])));
    MvcResult last = postJson(person, path, "{\"query\":\"" + term + "\"}");
    assertThat((Integer) JsonPath.read(body(last), "$.unreadableItems")).isEqualTo(1);
    outside.add(body(last) + headers(last));
    // The limit of the list (FR-018) is reached at the latest after 300 requests.
    for (int i = 0; i < 300 && last.getResponse().getStatus() != 429; i++) {
      last = postJson(person, path, "{\"query\":\"" + term + "\"}");
    }
    assertThat(last.getResponse().getStatus()).isEqualTo(429);
    outside.add(body(last) + headers(last));
    outside.addAll(everythingStored());
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(term).doesNotContain(names);
  }

  /**
   * 028 SC-006: a list that ends with 503, because its read cannot be recorded, leaves no trace.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("028: Begriff und Namen auch bei 503 ohne Protokolleintrag nirgends")
  void listMarkersNowhereWithoutEvent(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult created =
        postJson(
            person,
            "/api/mandates",
            MandateTestData.json(
                MandateTestData.createBody(UUID.randomUUID(), marked(MARKERS.get(0), IBAN))));
    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_LIST_READ, new IllegalStateException()))
        .when(events)
        .record(argThat(event -> event.type() == SecurityEventType.MANDATE_LIST_READ));

    List<String> outside = new ArrayList<>();
    // Company, first name and last name.
    List<String> names = List.of(MARKERS.get(9), MARKERS.get(10), MARKERS.get(0));
    for (String name : names) {
      MvcResult refused = postJson(person, "/api/mandates/list", "{\"query\":\"" + name + "\"}");
      assertThat(refused.getResponse().getStatus()).isEqualTo(503);
      outside.add(body(refused) + headers(refused));
    }
    outside.addAll(everythingStored());
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(names);
  }

  /**
   * Every document of every collection. The administrator reads it, also what the application role
   * may not read.
   *
   * @return the documents as text
   */
  private static List<String> everythingStored() {
    List<String> stored = new ArrayList<>();
    try (com.mongodb.client.MongoClient admin =
        de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      var database = admin.getDatabase(de.vera.next.support.MongoTestSupport.DATABASE);
      for (String collection : database.listCollectionNames()) {
        for (Document document : database.getCollection(collection).find()) {
          stored.add(document.toJson());
        }
      }
    }
    return stored;
  }

  /**
   * SC-008: zero occurrences of the markers outside the mandate answers themselves.
   *
   * @param output the captured technical log of the test
   */
  @Test
  @DisplayName("Markerwerte in keinem Log, Sicherheitsereignis, Fehler, Header oder Link")
  void markersNowhere(CapturedOutput output) throws Exception {
    TrustedPerson a = loggedIn();
    List<String> outside = new ArrayList<>();

    MvcResult created =
        postJson(
            a,
            "/api/mandates",
            MandateTestData.json(
                MandateTestData.createBody(UUID.randomUUID(), marked(MARKERS.get(0), IBAN))));
    String id = JsonPath.read(body(created), "$.id");
    outside.add(headers(created));
    outside.add(headers(list(a)));
    outside.add(headers(get(a, "/api/mandates/" + id)));

    ObjectNode invalid = JSON.createObjectNode().put("version", 0);
    invalid.set(
        "content",
        JSON.valueToTree(marked("x".repeat(201) + MARKERS.get(8), "DE00" + MARKERS.get(8))));
    MvcResult rejected =
        a.browser()
            .send(
                put("/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(invalid)));
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    outside.add(body(rejected) + headers(rejected));

    ObjectNode malformed = JSON.createObjectNode().put("version", 0);
    ObjectNode content = JSON.valueToTree(marked(MARKERS.get(0), IBAN));
    content.put(MARKERS.get(8), MARKERS.get(8));
    malformed.set("content", content);
    MvcResult unknownField =
        a.browser()
            .send(
                put("/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(malformed)));
    assertThat(unknownField.getResponse().getStatus()).isEqualTo(400);
    outside.add(body(unknownField) + headers(unknownField));

    ObjectNode changed = JSON.createObjectNode().put("version", 0);
    changed.set("content", JSON.valueToTree(marked(MARKERS.get(8), IBAN)));
    MvcResult updated =
        a.browser()
            .send(
                put("/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(changed)));
    outside.add(headers(updated));
    // 020 FR-021: closing, opening, the list, a version and the history leak no values.
    MvcResult closed =
        postJson(
            a,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":1,\"documentsHandedOverOn\":\"2026-11-20\"}");
    assertThat(closed.getResponse().getStatus()).isEqualTo(200);
    outside.add(headers(closed));
    MvcResult opened = postJson(a, "/api/mandates/" + id + "/versions", "{\"version\":2}");
    assertThat(opened.getResponse().getStatus()).isEqualTo(200);
    outside.add(headers(opened));
    // 027 FR-016: the totals at the cutoffs leave only in the body of the answer.
    MvcResult floors = get(a, "/api/mandates/" + id + "/versions/open/contribution-floors");
    assertThat(body(floors)).contains("777001.11");
    outside.add(headers(floors));
    outside.add(headers(get(a, "/api/mandates/" + id + "/versions")));
    outside.add(headers(get(a, "/api/mandates/" + id + "/versions/1")));
    outside.add(headers(get(a, "/api/mandates/" + id + "/history")));
    // 021 FR-019: the PDF leaves only as body; file name and headers carry no values.
    MvcResult pdf = get(a, "/api/mandates/" + id + "/versions/1/document");
    assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
    outside.add(headers(pdf));
    MvcResult terminated =
        postJson(
            a,
            "/api/mandates/" + id + "/termination",
            "{\"version\":3,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}");
    outside.add(headers(terminated));
    MvcResult revoked =
        postJson(
            a,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":4,\"receivedOn\":\"2026-04-02\"}");
    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    outside.add(headers(revoked));
    MvcResult objected =
        postJson(
            a,
            "/api/mandates/" + id + "/objection",
            "{\"version\":5,\"confirmed\":true,\"receivedOn\":\"2026-11-25\"}");
    assertThat(objected.getResponse().getStatus()).isEqualTo(204);
    outside.add(body(objected) + headers(objected));

    for (Document event : mongo.getCollection("security_events").find()) {
      outside.add(event.toJson());
    }
    for (Document entry : mongo.getCollection("change_log").find()) {
      entry.remove("changes");
      outside.add(entry.toJson());
    }
    for (Document mandate : mongo.getCollection("mandates").find()) {
      outside.add(mandate.toJson());
    }
    for (Document version : mongo.getCollection("mandate_versions").find()) {
      outside.add(version.toJson());
    }
    for (Document document : mongo.getCollection("mandate_version_documents").find()) {
      outside.add(document.toJson());
    }
    outside.add(output.getAll());

    String everything = String.join("\n", outside);
    for (String marker : MARKERS) {
      assertThat(everything).as(marker).doesNotContain(marker);
    }
    for (String marker : DIGIT_MARKERS) {
      assertThat(everything).as(marker).doesNotContain(marker);
    }
    assertThat(everything).doesNotContain(IBAN).doesNotContain("777001.11");
  }
}
