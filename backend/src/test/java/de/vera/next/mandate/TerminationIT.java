package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Integration tests of terminations, exclusions and revocations (tasks.md T084; US5; FR-027,
 * FR-028, FR-063 to FR-065, FR-069, FR-072; SC-009, SC-020). Today is 2026-11-29.
 */
class TerminationIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * Sends a JSON body.
   *
   * @param person the person
   * @param path the path
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult postJson(TrustedPerson person, String path, ObjectNode body)
      throws Exception {
    return person
        .browser()
        .send(
            post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * A body with kind and dates.
   *
   * @param kind the kind
   * @param receivedOn the receipt, or null
   * @param endsOn the day of the notice, or null
   * @return the body
   */
  private static ObjectNode kind(
      String kind, @Nullable String receivedOn, @Nullable String endsOn) {
    ObjectNode body = JSON.createObjectNode().put("kind", kind);
    if (receivedOn != null) {
      body.put("receivedOn", receivedOn);
    }
    if (endsOn != null) {
      body.put("endsOn", endsOn);
    }
    return body;
  }

  /**
   * Sends {@code terminateMandate} with confirmation. Unless the body says otherwise, the person
   * was warned of the immediate archiving only at an exclusion.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param body kind and dates
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult terminate(TrustedPerson person, String id, long version, ObjectNode body)
      throws Exception {
    if (!body.has("archivesImmediately")) {
      body.put("archivesImmediately", "NON_PAYMENT".equals(body.path("kind").asString()));
    }
    return postJson(
        person,
        "/api/mandates/" + id + "/termination",
        body.put("version", version).put("confirmed", true));
  }

  /**
   * Sends {@code revokeTermination}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param receivedOn receipt of the revocation, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult revoke(
      TrustedPerson person, String id, long version, @Nullable String receivedOn) throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    if (receivedOn != null) {
      body.put("receivedOn", receivedOn);
    }
    return postJson(person, "/api/mandates/" + id + "/termination/revocation", body);
  }

  /**
   * Reads a text of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the text
   * @throws Exception if the body cannot be read
   */
  private static String text(MvcResult result, String path) throws Exception {
    return JsonPath.read(body(result), path);
  }

  /**
   * Change log entries of an action.
   *
   * @param id the mandate
   * @param action the action
   * @return the entries
   */
  private List<Document> log(String id, String action) {
    return mongo
        .getCollection("change_log")
        .find(new Document("subjectId", id).append("action", action))
        .into(new java.util.ArrayList<>());
  }

  /** The preview shows end and archiving and changes nothing. */
  @Test
  @DisplayName("Vorschau zeigt Vertragsende und ändert nichts")
  void previewChangesNothing() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult preview =
        postJson(
            a,
            "/api/mandates/" + id + "/termination/preview",
            kind("ORDINARY", "2026-09-30", null));

    assertThat(preview.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(preview, "$.endsOn")).isEqualTo("2026-12-31");
    assertThat((Boolean) JsonPath.read(body(preview), "$.archivesImmediately")).isFalse();
    String stored = body(get(a, "/api/mandates/" + id));
    assertThat((Integer) JsonPath.read(stored, "$.version")).isZero();
    Object termination = JsonPath.read(stored, "$.termination");
    assertThat(termination).isNull();
    assertThat(count("change_log", new Document("action", "TERMINATED"))).isZero();
  }

  /** Scenarios 1, 2 and 8: the end follows from receipt and kind; the mandate stays active. */
  @Test
  @DisplayName("Kündigung: 30.09. → 31.12., 01.10. → 31.12. Folgejahr, Todesfall 15.11. → 31.12.")
  void terminations() throws Exception {
    TrustedPerson a = loggedIn();
    String early = createMandate(a);
    String late = createMandate(a);
    String death = createMandate(a);

    MvcResult first = terminate(a, early, 0, kind("ORDINARY", "2026-09-30", null));
    MvcResult second = terminate(a, late, 0, kind("ORDINARY", "2026-10-01", null));
    MvcResult third = terminate(a, death, 0, kind("DEATH", "2026-11-15", null));

    assertThat(text(first, "$.termination.endsOn")).isEqualTo("2026-12-31");
    assertThat(text(first, "$.status")).isEqualTo("ACTIVE");
    assertThat(text(second, "$.termination.endsOn")).isEqualTo("2027-12-31");
    assertThat(text(third, "$.termination.endsOn")).isEqualTo("2026-12-31");
    assertThat(text(third, "$.termination.kind")).isEqualTo("DEATH");
    Document entry = log(early, "TERMINATED").get(0);
    assertThat(entry.get("actorId")).isEqualTo(a.id().value());
    assertThat(entry.getList("fields", String.class))
        .containsExactly("termination.kind", "termination.endsOn", "termination.receivedOn");
  }

  /** Scenario 9: a termination for death with receipt before 1 October is rejected. */
  @Test
  @DisplayName("Todesfall mit Eingang vor dem 1.10. wird abgewiesen")
  void deathBeforeOctober() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = terminate(a, id, 0, kind("DEATH", "2026-09-30", null));

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(text(result, "$.errors[0].code")).isEqualTo("DEATH_ONLY_FROM_OCTOBER");
    assertThat(log(id, "TERMINATED")).isEmpty();
  }

  /** Scenario 3: a terminated mandate stays editable; the revocation removes the end (FR-064). */
  @Test
  @DisplayName("gekündigt bleibt änderbar, Rücknahme entfernt das Vertragsende")
  void editableAndRevocable() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null));

    ObjectNode change = JSON.createObjectNode().put("version", 1);
    change.set("content", JSON.valueToTree(MandateTestData.valid()));
    ((ObjectNode) change.get("content")).put("publicNote", "nach der Kündigung geändert");
    MvcResult updated =
        a.browser()
            .send(
                put("/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(change)));
    MvcResult revoked = revoke(a, id, 2, "2026-04-02");
    MvcResult again = revoke(a, id, 3, "2026-04-02");

    assertThat(updated.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(updated, "$.termination.endsOn")).isEqualTo("2026-12-31");
    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    Object termination = JsonPath.read(body(revoked), "$.termination");
    assertThat(termination).isNull();
    assertThat(log(id, "TERMINATION_REVOKED")).hasSize(1);
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(text(again, "$.code")).isEqualTo("NOT_TERMINATED");
  }

  /** A second ordinary termination is a conflict. */
  @Test
  @DisplayName("zweite Kündigung → ALREADY_TERMINATED")
  void alreadyTerminated() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null));

    MvcResult result = terminate(a, id, 1, kind("ORDINARY", "2026-04-01", null));

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(text(result, "$.code")).isEqualTo("ALREADY_TERMINATED");
  }

  /** FR-065: a termination ending in an earlier year archives at once. */
  @Test
  @DisplayName("Vertragsende in früherem Jahr → sofort archiviert")
  void endInEarlierYear() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result =
        terminate(a, id, 0, kind("ORDINARY", "2025-03-01", null).put("archivesImmediately", true));

    assertThat(text(result, "$.status")).isEqualTo("ARCHIVED");
    assertThat(text(result, "$.termination.endsOn")).isEqualTo("2025-12-31");
    assertThat(log(id, "TERMINATED").get(0).getList("fields", String.class)).contains("status");
    assertThat(
            mongo
                .getCollection("mandates")
                .find(new Document("_id", id))
                .first()
                .getString("status"))
        .isEqualTo("ARCHIVED");
  }

  /**
   * FR-027, FR-065 (#139): the turn of the year lies between the preview and the confirmation. The
   * person was not warned of the final archiving, so nothing changes until they were.
   */
  @Test
  @DisplayName("Jahreswechsel zwischen Vorschau und Bestätigung: ohne Warnung keine Archivierung")
  void turnOfTheYearWhileConfirming() throws Exception {
    clock.setBerlinTime(java.time.LocalDateTime.of(2026, 12, 31, 23, 50));
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String preview = "/api/mandates/" + id + "/termination/preview";
    MvcResult before = postJson(a, preview, kind("ORDINARY", "2026-03-01", null));
    clock.setBerlinTime(java.time.LocalDateTime.of(2027, 1, 1, 0, 0));

    MvcResult notWarned = terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null));

    assertThat((Boolean) JsonPath.read(body(before), "$.archivesImmediately")).isFalse();
    assertThat(problem(notWarned)).isEqualTo("409 WOULD_ARCHIVE");
    MvcResult unchanged = get(a, "/api/mandates/" + id);
    assertThat(text(unchanged, "$.status")).isEqualTo("ACTIVE");
    assertThat((Integer) JsonPath.read(body(unchanged), "$.version")).isZero();
    Object termination = JsonPath.read(body(unchanged), "$.termination");
    assertThat(termination).isNull();
    assertThat(log(id, "TERMINATED")).isEmpty();

    MvcResult after = postJson(a, preview, kind("ORDINARY", "2026-03-01", null));
    MvcResult warned =
        terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null).put("archivesImmediately", true));

    assertThat((Boolean) JsonPath.read(body(after), "$.archivesImmediately")).isTrue();
    assertThat(text(warned, "$.status")).isEqualTo("ARCHIVED");
    assertThat(text(warned, "$.termination.endsOn")).isEqualTo("2026-12-31");
  }

  /** #139: the request must say whether the person was warned; also an exclusion needs it. */
  @Test
  @DisplayName("ohne Angabe zur Warnung → 400; Ausschluss ohne Warnung → 409")
  void requiresStatementOfWarning() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    ObjectNode missing =
        kind("ORDINARY", "2026-03-01", null).put("version", 0).put("confirmed", true);
    ObjectNode exclusion =
        kind("NON_PAYMENT", null, "2026-05-15").put("archivesImmediately", false);

    MvcResult withoutStatement = postJson(a, "/api/mandates/" + id + "/termination", missing);
    MvcResult notWarned = terminate(a, id, 0, exclusion);

    assertThat(withoutStatement.getResponse().getStatus()).isEqualTo(400);
    assertThat(problem(notWarned)).isEqualTo("409 WOULD_ARCHIVE");
    assertThat(versionOf(a, id)).isZero();
  }

  /**
   * Scenarios 10 and 6, FR-069: an exclusion archives at once, replaces a termination, is final.
   */
  @Test
  @DisplayName("Ausschluss archiviert sofort, ersetzt die Kündigung, ist nicht rücknehmbar")
  void exclusion() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null));

    MvcResult excluded = terminate(a, id, 1, kind("NON_PAYMENT", null, "2026-05-15"));

    assertThat(excluded.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(excluded, "$.status")).isEqualTo("ARCHIVED");
    assertThat(text(excluded, "$.termination.kind")).isEqualTo("NON_PAYMENT");
    assertThat(text(excluded, "$.termination.endsOn")).isEqualTo("2026-05-15");
    Object received = JsonPath.read(body(excluded), "$.termination.receivedOn");
    assertThat(received).isNull();

    ObjectNode change = JSON.createObjectNode().put("version", 2);
    change.set("content", JSON.valueToTree(MandateTestData.valid()));
    List<Integer> statuses =
        List.of(
            revoke(a, id, 2, "2026-04-02").getResponse().getStatus(),
            terminate(a, id, 2, kind("ORDINARY", "2026-04-01", null)).getResponse().getStatus(),
            a.browser()
                .send(
                    put("/api/mandates/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(change)))
                .getResponse()
                .getStatus());
    assertThat(statuses).containsOnly(409);
    assertThat(count("security_events", new Document("type", "ARCHIVED_CHANGE_REJECTED")))
        .isEqualTo(3);
    assertThat(log(id, "TERMINATED")).hasSize(2);
  }

  /**
   * FR-072, SC-020: without explicit confirmation nothing changes.
   *
   * @param confirmation the sent confirmation, or "missing"
   */
  @ParameterizedTest
  @ValueSource(strings = {"false", "missing", "text"})
  @DisplayName("ohne confirmed: true → 400, keine Änderung")
  void requiresConfirmation(String confirmation) throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    ObjectNode body =
        kind("NON_PAYMENT", null, "2026-05-15").put("version", 0).put("archivesImmediately", true);
    switch (confirmation) {
      case "false" -> body.put("confirmed", false);
      case "text" -> body.put("confirmed", "true");
      default -> {}
    }

    MvcResult result = postJson(a, "/api/mandates/" + id + "/termination", body);

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(text(get(a, "/api/mandates/" + id), "$.status")).isEqualTo("ACTIVE");
    assertThat(log(id, "TERMINATED")).isEmpty();
  }

  /** Foreign mandates behave as missing ones; outdated versions are rejected. */
  @Test
  @DisplayName("fremd wie nicht vorhanden, veraltete Version abgewiesen")
  void foreignAndStale() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);
    String own = createMandate(a);

    MvcResult foreignAnswer = terminate(a, foreign, 0, kind("ORDINARY", "2026-03-01", null));
    MvcResult stale = terminate(a, own, 5, kind("ORDINARY", "2026-03-01", null));

    assertThat(foreignAnswer.getResponse().getStatus()).isEqualTo(404);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(text(stale, "$.code")).isEqualTo("STALE_VERSION");
  }

  /** FR-056, SC-009: terminations count against the daily change limit. */
  @Test
  @DisplayName("Kündigung zählt zur Tagesgrenze der Änderungen")
  void usageLimit() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", a.id() + ":MANDATE_CHANGE:2026-11-29")
                .append("count", 20)
                .append("userId", a.id().value())
                .append("kind", "MANDATE_CHANGE")
                .append("expireAt", Date.from(clock.instant().plus(Duration.ofDays(2)))));

    MvcResult result = terminate(a, id, 0, kind("ORDINARY", "2026-03-01", null));

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    Object termination = JsonPath.read(body(get(a, "/api/mandates/" + id)), "$.termination");
    assertThat(termination).isNull();
  }

  /**
   * Sends a correction with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param path {@code termination} or {@code termination/revocation}
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult recordedInError(
      TrustedPerson person, String id, long version, String path) throws Exception {
    if ("termination/revocation".equals(path)) {
      return undoRevocation(person, id, version, false);
    }
    return postJson(
        person,
        "/api/mandates/" + id + "/" + path + "/error",
        JSON.createObjectNode().put("version", version).put("confirmed", true));
  }

  /**
   * Undoes the last revocation with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param warned whether the person was warned that the mandate is archived at once
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult undoRevocation(
      TrustedPerson person, String id, long version, boolean warned) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation/error",
        JSON.createObjectNode()
            .put("version", version)
            .put("confirmed", true)
            .put("archivesImmediately", warned));
  }

  /**
   * Status and code of an answer.
   *
   * @param result the result
   * @return for example {@code 409 ARCHIVED}
   * @throws Exception if the body cannot be read
   */
  private static String problem(MvcResult result) throws Exception {
    return result.getResponse().getStatus() + " " + text(result, "$.code");
  }

  /**
   * Counted changes of the day.
   *
   * @param person the person
   * @return the count
   */
  private int counted(TrustedPerson person) {
    Document found =
        mongo
            .getCollection("usage_limits")
            .find(new Document("userId", person.id().value()).append("kind", "MANDATE_CHANGE"))
            .first();
    return found == null ? 0 : found.getInteger("count");
  }

  /** 030 FR-001 to FR-004, FR-023: a revocation needs its receipt and stays visible. */
  @Test
  @DisplayName("Rücknahme nur mit gültigem Termin; der Verlauf nennt ihn")
  void revocationWithReceipt() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    int before = counted(a);

    assertThat(revoke(a, id, 1, "2026-3-1").getResponse().getStatus()).isEqualTo(400);
    List<String> codes = new java.util.ArrayList<>();
    for (String wrong : java.util.Arrays.asList(null, "2026-02-30", "2026-03-09", "2026-11-30")) {
      MvcResult rejected = revoke(a, id, 1, wrong);
      assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
      assertThat(text(rejected, "$.errors[0].field")).isEqualTo("receivedOn");
      codes.add(text(rejected, "$.errors[0].code"));
    }
    assertThat(codes).containsExactly("REQUIRED", "FORMAT", "BEFORE_TERMINATION", "DATE_RANGE");
    assertThat(counted(a)).isEqualTo(before);
    assertThat(log(id, "TERMINATION_REVOKED")).isEmpty();

    MvcResult revoked = revoke(a, id, 1, "2026-03-10");

    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(revoked, "$.pastTerminations[0].revokedOn")).isEqualTo("2026-03-10");
    assertThat(text(revoked, "$.pastTerminations[0].receivedOn")).isEqualTo("2026-03-10");
    assertThat(text(revoked, "$.pastTerminations[0].endsOn")).isEqualTo("2026-12-31");
    assertThat(text(revoked, "$.pastTerminations[0].end")).isEqualTo("REVOKED");
    assertThat((Boolean) JsonPath.read(body(revoked), "$.lettersAddable")).isTrue();
    assertThat((Boolean) JsonPath.read(body(revoked), "$.revocationUndo.archivesImmediately"))
        .isFalse();
    assertThat(counted(a)).isEqualTo(before + 1);
    assertThat(log(id, "TERMINATION_REVOKED").getFirst().getList("fields", String.class))
        .containsExactly(
            "termination.kind",
            "termination.endsOn",
            "termination.receivedOn",
            "termination.revokedOn");
  }

  /** 030 FR-004, FR-005: only the current termination counts; the numbers go on. */
  @Test
  @DisplayName("mehrfach gekündigt und zurückgenommen: nur die geltende Kündigung zählt")
  void severalTerminations() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    revoke(a, id, 1, "2026-04-01");
    terminate(a, id, 2, kind("ORDINARY", "2026-05-10", null));
    MvcResult secondRevoked = revoke(a, id, 3, "2026-06-01");
    MvcResult third = terminate(a, id, 4, kind("ORDINARY", "2026-10-05", null));

    assertThat((List<?>) JsonPath.read(body(secondRevoked), "$.pastTerminations")).hasSize(2);
    assertThat((Integer) JsonPath.read(body(third), "$.termination.number")).isEqualTo(3);
    assertThat(text(third, "$.termination.endsOn")).isEqualTo("2027-12-31");
    assertThat((List<?>) JsonPath.read(body(third), "$.pastTerminations[*].number"))
        .isEqualTo(List.of(1, 2));
    Object undo = JsonPath.read(body(third), "$.revocationUndo");
    assertThat(undo).isNull();
    assertThat(text(third, "$.status")).isEqualTo("ACTIVE");
  }

  /** 030 FR-004: a termination replaced by an exclusion stays visible and final. */
  @Test
  @DisplayName("Ausschluss nach Kündigung: Kündigung steht als ersetzt im Verlauf")
  void exclusionKeepsTermination() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));

    MvcResult excluded = terminate(a, id, 1, kind("NON_PAYMENT", null, "2026-05-15"));

    assertThat(text(excluded, "$.pastTerminations[0].end")).isEqualTo("EXCLUDED");
    Object revokedOn = JsonPath.read(body(excluded), "$.pastTerminations[0].revokedOn");
    assertThat(revokedOn).isNull();
    assertThat(problem(revoke(a, id, 2, "2026-06-01"))).isEqualTo("409 ARCHIVED");
    assertThat(problem(recordedInError(a, id, 2, "termination"))).isEqualTo("409 ARCHIVED");
    assertThat(problem(recordedInError(a, id, 2, "termination/revocation")))
        .isEqualTo("409 ARCHIVED");
  }

  /** 030 tasks T007: other changes keep the earlier terminations. */
  @Test
  @DisplayName("der Verlauf bleibt bei Änderung, Position und Version erhalten")
  void historySurvivesChanges() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    revoke(a, id, 1, "2026-04-01");

    updateMandate(a, id, 2, MandateTestData.valid());
    addGeneralPosition(a, id, versionOf(a, id), "deadStockSingleItems", "100.00");
    closeVersion(a, id);

    assertThat(text(get(a, "/api/mandates/" + id), "$.pastTerminations[0].revokedOn"))
        .isEqualTo("2026-04-01");
  }

  /** 030 FR-006, FR-007: a termination recorded by mistake disappears with its own log entry. */
  @Test
  @DisplayName("Kündigung irrtümlich erfasst: entfernt, eigene Vorgangsart, kein Verlauf")
  void terminationInError() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    assertThat(problem(recordedInError(a, id, 0, "termination"))).isEqualTo("409 NOT_TERMINATED");
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    int before = counted(a);

    assertThat(problem(recordedInError(a, id, 0, "termination"))).isEqualTo("409 STALE_VERSION");
    MvcResult removed = recordedInError(a, id, 1, "termination");

    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    Object termination = JsonPath.read(body(removed), "$.termination");
    assertThat(termination).isNull();
    assertThat((List<?>) JsonPath.read(body(removed), "$.pastTerminations")).isEmpty();
    assertThat(counted(a)).isEqualTo(before + 1);
    assertThat(log(id, "TERMINATION_RECORDED_IN_ERROR")).hasSize(1);
    assertThat(log(id, "TERMINATION_REVOKED")).isEmpty();
  }

  /** 030 FR-008: a revocation recorded by mistake is undone, the termination counts again. */
  @Test
  @DisplayName("Rücknahme irrtümlich erfasst: Kündigung gilt wieder; danach auch diese aufhebbar")
  void revocationInError() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    assertThat(problem(recordedInError(a, id, 0, "termination/revocation")))
        .isEqualTo("409 NOT_REVOKED");
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    assertThat(problem(recordedInError(a, id, 1, "termination/revocation")))
        .isEqualTo("409 NOT_REVOKED");
    revoke(a, id, 1, "2026-04-01");

    MvcResult undone = recordedInError(a, id, 2, "termination/revocation");

    assertThat(undone.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(undone, "$.termination.receivedOn")).isEqualTo("2026-03-10");
    assertThat((Integer) JsonPath.read(body(undone), "$.termination.number")).isEqualTo(1);
    assertThat((List<?>) JsonPath.read(body(undone), "$.pastTerminations")).isEmpty();
    assertThat(log(id, "REVOCATION_RECORDED_IN_ERROR").getFirst().getList("fields", String.class))
        .contains("termination.revokedOn", "termination.endsOn");
    assertThat(recordedInError(a, id, 3, "termination").getResponse().getStatus()).isEqualTo(200);
  }

  /** 030 FR-008: not after a new termination; archives at once if the end is in an earlier year. */
  @Test
  @DisplayName(
      "Rücknahme irrtümlich: nicht nach neuer Kündigung; Vertragsende im Vorjahr archiviert")
  void revocationInErrorLater() throws Exception {
    TrustedPerson a = loggedIn();
    String again = createMandate(a);
    terminate(a, again, 0, kind("ORDINARY", "2026-03-10", null));
    revoke(a, again, 1, "2026-04-01");
    terminate(a, again, 2, kind("ORDINARY", "2026-05-01", null));
    assertThat(problem(recordedInError(a, again, 3, "termination/revocation")))
        .isEqualTo("409 NOT_REVOKED");

    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));
    revoke(a, id, 1, "2026-04-01");
    clock.setBerlinTime(java.time.LocalDateTime.of(2027, 1, 4, 9, 0));
    TrustedPerson later = logInAgain(a);
    MvcResult shown = get(later, "/api/mandates/" + id);
    // The person confirmed before the turn of the year and was not warned (030 FR-008).
    MvcResult notWarned = recordedInError(later, id, 2, "termination/revocation");
    MvcResult undone = undoRevocation(later, id, 2, true);

    assertThat((Boolean) JsonPath.read(body(shown), "$.revocationUndo.archivesImmediately"))
        .isTrue();
    assertThat(problem(notWarned)).isEqualTo("409 WOULD_ARCHIVE");
    assertThat(text(undone, "$.status")).isEqualTo("ARCHIVED");
    assertThat(log(id, "REVOCATION_RECORDED_IN_ERROR").getFirst().getList("fields", String.class))
        .contains("status");
  }

  /**
   * 030 FR-009: both corrections need the confirmation and an own mandate.
   *
   * @param path the correction
   */
  @ParameterizedTest
  @ValueSource(strings = {"termination", "termination/revocation"})
  @DisplayName("irrtümlich erfasst: ohne Bestätigung 400, fremdes Mandat wie nicht vorhanden")
  void correctionsNeedConfirmation(String path) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    terminate(a, id, 0, kind("ORDINARY", "2026-03-10", null));

    MvcResult unconfirmed =
        postJson(
            a,
            "/api/mandates/" + id + "/" + path + "/error",
            JSON.createObjectNode().put("version", 1));

    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(400);
    assertThat(recordedInError(b, id, 1, path).getResponse().getStatus()).isEqualTo(404);
    assertThat(versionOf(a, id)).isEqualTo(1);
  }
}
