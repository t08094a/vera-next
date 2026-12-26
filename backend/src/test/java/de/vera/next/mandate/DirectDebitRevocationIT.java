package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests of the revocation of the direct debit authorisation of an archived mandate (027
 * FR-024), the only change an archived mandate allows (001 FR-028). Today is 2026-11-29.
 */
class DirectDebitRevocationIT extends MandateIntegrationTest {

  /**
   * Sends the revocation.
   *
   * @param person the person
   * @param id the mandate
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult revoke(TrustedPerson person, String id, String body) throws Exception {
    return person
        .browser()
        .sendJson(post("/api/mandates/" + id + "/direct-debit/revocation"), body);
  }

  /**
   * Body with confirmation.
   *
   * @param version the version
   * @return the body
   */
  private static String confirmed(long version) {
    return "{\"version\":" + version + ",\"confirmed\":true}";
  }

  /**
   * Reads the conflict code.
   *
   * @param result the result
   * @return the code of a 409
   * @throws Exception if the body cannot be read
   */
  private static String conflict(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    return JsonPath.read(body(result), "$.code");
  }

  /**
   * Creates an archived mandate with direct debit.
   *
   * @param owner the trusted person
   * @return the public ID
   * @throws Exception if a request fails
   */
  private String archived(TrustedPerson owner) throws Exception {
    String id = createMandate(owner);
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append(
                "termination",
                new Document("kind", "ORDINARY")
                    .append("endsOn", "2025-12-31")
                    .append("receivedOn", "2025-03-01")));
    return id;
  }

  /**
   * Reads the stored mandate.
   *
   * @param id the mandate
   * @return the document
   */
  private Document stored(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /** Nur Ermächtigung und Bankverbindung entfallen; alles andere bleibt, auch der Status. */
  @Test
  @DisplayName("archiviert: Widerruf entfernt nur Ermächtigung und Bankverbindung, protokolliert")
  void revokes() throws Exception {
    TrustedPerson a = loggedIn();
    String id = archived(a);
    Map<String, Object> before = JsonPath.read(body(get(a, "/api/mandates/" + id)), "$");
    Document storedBefore = stored(id);

    MvcResult result = revoke(a, id, confirmed(0));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    Map<String, Object> after = JsonPath.read(body(result), "$");
    assertThat(after).containsEntry("status", "ARCHIVED").containsEntry("version", 1);
    Map<String, Object> content = JsonPath.read(body(result), "$.content");
    Map<String, Object> contentBefore = new HashMap<>(JsonPath.read(before, "$.content"));
    contentBefore.put("directDebit", false);
    contentBefore.put("bankAccount", null);
    assertThat(content).isEqualTo(contentBefore);
    Document storedAfter = stored(id);
    for (String field : storedBefore.keySet()) {
      if (!List.of("content", "version", "updatedAt").contains(field)) {
        assertThat(storedAfter.get(field)).as(field).isEqualTo(storedBefore.get(field));
      }
    }
    List<Document> log =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(log).hasSize(1);
    assertThat(log.get(0).get("actorId")).isEqualTo(a.id().value());
    assertThat(log.get(0).getList("fields", String.class))
        .containsExactlyInAnyOrder("directDebit", "bankAccount.accountHolder", "bankAccount.iban");
    assertThat(conflict(revoke(a, id, confirmed(1)))).isEqualTo("NO_DIRECT_DEBIT");
  }

  /** Vor dem nächtlichen Lauf gilt ein beendetes Mandat schon als archiviert (001 FR-065). */
  @Test
  @DisplayName("Vertrag beendet, Archivierung noch nicht gespeichert: Widerruf möglich")
  void endedButNotYetStored() throws Exception {
    TrustedPerson a = loggedIn();
    String id = archived(a);
    storeDirectly(id, new Document("status", "ACTIVE"));

    MvcResult result = revoke(a, id, confirmed(0));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(stored(id).getString("status")).isEqualTo("ACTIVE");
  }

  /** Aktive Mandate gehen über „Bearbeiten“, veraltete Stände werden abgewiesen. */
  @Test
  @DisplayName("aktiv → NOT_ARCHIVED, veraltet → STALE_VERSION, fremd wie nicht vorhanden")
  void refused() throws Exception {
    TrustedPerson a = loggedIn();
    String active = createMandate(a);
    String own = archived(a);
    String foreign = archived(loggedIn());

    assertThat(conflict(revoke(a, active, confirmed(0)))).isEqualTo("NOT_ARCHIVED");
    assertThat(conflict(revoke(a, own, confirmed(4)))).isEqualTo("STALE_VERSION");
    assertThat(revoke(a, foreign, confirmed(0)).getResponse().getStatus()).isEqualTo(404);
    assertThat(stored(active).get("version", Number.class).longValue()).isZero();
    assertThat(stored(own).get("version", Number.class).longValue()).isZero();
    assertThat(stored(foreign).get("version", Number.class).longValue()).isZero();
  }

  /** Nach dem Löschen von Angaben oder einer Einschränkung (004) bleibt das Mandat gesperrt. */
  @Test
  @DisplayName("reduziert → ARCHIVED mit Ereignis, eingeschränkt → 404; Vermerke bleiben")
  void retentionMarks() throws Exception {
    TrustedPerson a = loggedIn();
    String reduced = archived(a);
    String restricted = archived(a);
    Date marked = Date.from(clock.instant());
    storeDirectly(reduced, new Document("retention", new Document("reducedAt", marked)));
    storeDirectly(restricted, new Document("retention", new Document("restrictedAt", marked)));

    assertThat(conflict(revoke(a, reduced, confirmed(0)))).isEqualTo("ARCHIVED");
    assertThat(revoke(a, restricted, confirmed(0)).getResponse().getStatus()).isEqualTo(404);

    assertThat(count("security_events", new Document("type", "ARCHIVED_CHANGE_REJECTED")))
        .isEqualTo(1);
    assertThat(stored(reduced).get("retention", Document.class)).containsEntry("reducedAt", marked);
    assertThat(stored(reduced).get("version", Number.class).longValue()).isZero();
  }

  /**
   * Ohne ausdrückliche Bestätigung ändert sich nichts.
   *
   * @param body the body without confirmation
   */
  @ParameterizedTest
  @ValueSource(strings = {"{\"version\":0}", "{\"version\":0,\"confirmed\":false}", "{}"})
  @DisplayName("ohne confirmed: true → 400, keine Änderung")
  void requiresConfirmation(String body) throws Exception {
    TrustedPerson a = loggedIn();
    String id = archived(a);

    assertThat(revoke(a, id, body).getResponse().getStatus()).isEqualTo(400);
    assertThat(stored(id).get("version", Number.class).longValue()).isZero();
  }
}
