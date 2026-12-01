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
   * Sends {@code terminateMandate} with confirmation.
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
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult revoke(TrustedPerson person, String id, long version) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation",
        JSON.createObjectNode().put("version", version));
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
    MvcResult revoked = revoke(a, id, 2);
    MvcResult again = revoke(a, id, 3);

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

    MvcResult result = terminate(a, id, 0, kind("ORDINARY", "2025-03-01", null));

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
            revoke(a, id, 2).getResponse().getStatus(),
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
    ObjectNode body = kind("NON_PAYMENT", null, "2026-05-15").put("version", 0);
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
}
