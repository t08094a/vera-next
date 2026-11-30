package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests of the objection (tasks.md T099; US7; FR-067, FR-068, FR-072; SC-017). Today is
 * 2026-11-29 in Berlin.
 */
class ObjectionIT extends MandateIntegrationTest {

  /**
   * Sends {@code recordObjection} with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param receivedOn the receipt
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult object(TrustedPerson person, String id, String receivedOn) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/objection",
        "{\"version\":0,\"confirmed\":true,\"receivedOn\":\"" + receivedOn + "\"}");
  }

  /**
   * Stored status of a mandate.
   *
   * @param id the mandate
   * @return the status
   */
  private String status(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate.getString("status");
  }

  /** Scenario 5: the objection deletes the mandate and keeps handover and receipt in the log. */
  @Test
  @DisplayName("Widerspruch löscht das Mandat, Protokoll mit Aushändigung und Eingang")
  void recordsObjection() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, MandateTestData.withHandover("2026-11-20"));
    assertThat(
            JsonPath.<String>read(body(get(a, "/api/mandates/" + id)), "$.objectionPossibleUntil"))
        .isEqualTo("2026-12-10");

    MvcResult result = object(a, id, "2026-11-25");

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
    assertThat(status(id)).isEqualTo("DELETED");
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    assertThat(mandate.containsKey("content")).isFalse();
    assertThat(mandate.containsKey("dataKey")).isFalse();
    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "OBJECTED"))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.get("actorId")).isEqualTo(a.id().value());
    assertThat(entry.get("details", Document.class))
        .containsEntry("documentsHandedOverOn", "2026-11-20")
        .containsEntry("receivedOn", "2026-11-25");
    assertThat(entry.containsKey("changes")).isFalse();
    assertThat(get(a, "/api/mandates/" + id).getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Scenario 6: the receipt lies between handover and 14 days after it, not in the future.
   *
   * @param receivedOn the receipt
   */
  @ParameterizedTest
  @ValueSource(strings = {"2026-11-09", "2026-11-25", "2026-11-30"})
  @DisplayName("Eingang vor der Aushändigung, mehr als 14 Tage danach oder in der Zukunft → 422")
  void receiptRange(String receivedOn) throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, MandateTestData.withHandover("2026-11-10"));

    MvcResult result = object(a, id, receivedOn);

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(JsonPath.<String>read(body(result), "$.errors[0].field")).isEqualTo("receivedOn");
    assertThat(status(id)).isEqualTo("ACTIVE");
  }

  /** A malformed receipt is rejected at the boundary, before any rule of the mandate. */
  @Test
  @DisplayName("Eingang im falschen Format → 400")
  void malformedReceipt() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, MandateTestData.withHandover("2026-11-10"));

    assertThat(object(a, id, "29.11.2026").getResponse().getStatus()).isEqualTo(400);
    assertThat(status(id)).isEqualTo("ACTIVE");
  }

  /** The 14th day after the handover is still a valid receipt. */
  @Test
  @DisplayName("Eingang am 14. Tag nach der Aushändigung ist zulässig")
  void lastReceiptDay() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, MandateTestData.withHandover("2026-11-10"));

    assertThat(object(a, id, "2026-11-24").getResponse().getStatus()).isEqualTo(204);
  }

  /** Scenario 6: without recorded handover no objection is possible. */
  @Test
  @DisplayName("ohne erfasste Aushändigung → OBJECTION_NOT_POSSIBLE")
  void withoutHandover() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = object(a, id, "2026-11-25");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(JsonPath.<String>read(body(result), "$.code")).isEqualTo("OBJECTION_NOT_POSSIBLE");
    assertThat(count("security_events", new Document("type", "DELETION_REJECTED"))).isEqualTo(1);
    assertThat(status(id)).isEqualTo("ACTIVE");
  }

  /** The objection can be recorded until the end of the 20th day after the handover. */
  @Test
  @DisplayName("Erfassung bis zum Ablauf des 20. Tages nach der Aushändigung")
  void objectionPeriod() throws Exception {
    TrustedPerson a = loggedIn();
    String lastDay = createMandate(a, MandateTestData.withHandover("2026-11-09"));
    String tooLate = createMandate(a, MandateTestData.withHandover("2026-11-09"));
    storeDirectly(tooLate, new Document("documentsHandedOverOn", "2026-11-08"));

    MvcResult accepted = object(a, lastDay, "2026-11-20");
    MvcResult rejected = object(a, tooLate, "2026-11-20");

    assertThat(accepted.getResponse().getStatus()).isEqualTo(204);
    assertThat(rejected.getResponse().getStatus()).isEqualTo(409);
    assertThat(JsonPath.<String>read(body(rejected), "$.code")).isEqualTo("OBJECTION_NOT_POSSIBLE");
    Object until =
        JsonPath.read(body(get(a, "/api/mandates/" + tooLate)), "$.objectionPossibleUntil");
    assertThat(until).isNull();
  }

  /** A terminated mandate cannot be objected to; a foreign one looks like a missing one. */
  @Test
  @DisplayName("gekündigt → TERMINATED, fremd → wie nicht vorhanden")
  void terminatedAndForeign() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String terminated = createMandate(a, MandateTestData.withHandover("2026-11-20"));
    String foreign = createMandate(b, MandateTestData.withHandover("2026-11-20"));
    storeDirectly(
        terminated,
        new Document(
            "termination",
            new Document("kind", "ORDINARY")
                .append("endsOn", "2026-12-31")
                .append("receivedOn", "2026-11-21")));

    MvcResult first = object(a, terminated, "2026-11-25");
    MvcResult second = object(a, foreign, "2026-11-25");

    assertThat(JsonPath.<String>read(body(first), "$.code")).isEqualTo("TERMINATED");
    assertThat(second.getResponse().getStatus()).isEqualTo(404);
    assertThat(status(foreign)).isEqualTo("ACTIVE");
  }

  /** FR-072: without explicit confirmation nothing is deleted. */
  @Test
  @DisplayName("ohne confirmed: true → 400")
  void requiresConfirmation() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, MandateTestData.withHandover("2026-11-20"));

    MvcResult result =
        postJson(
            a,
            "/api/mandates/" + id + "/objection",
            "{\"version\":0,\"receivedOn\":\"2026-11-25\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(status(id)).isEqualTo("ACTIVE");
  }
}
