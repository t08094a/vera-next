package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Integration tests of the deletion as mistaken creation (tasks.md T098; US7; FR-013, FR-021,
 * FR-029, FR-066, FR-067, FR-072; SC-019).
 */
class ErroneousDeletionIT extends MandateIntegrationTest {

  /**
   * Sends {@code deleteErroneousMandate} with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult delete(TrustedPerson person, String id, long version) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/deletion",
        "{\"version\":" + version + ",\"confirmed\":true}");
  }

  /**
   * The stored mandate.
   *
   * @param id the mandate
   * @return the document
   */
  private Document stored(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate;
  }

  /**
   * The code of a problem answer.
   *
   * @param result the result
   * @return the code
   * @throws Exception if the body cannot be read
   */
  private static String code(MvcResult result) throws Exception {
    return JsonPath.read(body(result), "$.code");
  }

  /** Scenario 1: the mandate is gone everywhere; values and key are removed, names stay. */
  @Test
  @DisplayName(
      "Fehlanlage gelöscht: nirgends sichtbar, Inhalt und Schlüssel entfernt, Feldnamen bleiben")
  void deletes() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = delete(a, id, 0);

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
    Document mandate = stored(id);
    assertThat(mandate.getString("status")).isEqualTo("DELETED");
    assertThat(mandate.getDate("deletedAt").toInstant()).isEqualTo(clock.instant());
    assertThat(mandate.containsKey("content")).isFalse();
    assertThat(mandate.containsKey("dataKey")).isFalse();
    assertThat(mandate.getInteger("mandateNumber")).isEqualTo(30000);
    assertThat(JsonPath.<List<Object>>read(body(get(a, "/api/mandates")), "$.items")).isEmpty();
    assertThat(
            JsonPath.<List<Object>>read(body(get(a, "/api/mandates?status=ARCHIVED")), "$.items"))
        .isEmpty();
    MvcResult opened = get(a, "/api/mandates/" + id);
    MvcResult unknown = get(a, "/api/mandates/AAAAAAAAAAAAAAAAAAAAAA");
    assertThat(opened.getResponse().getStatus()).isEqualTo(404);
    assertThat(code(opened)).isEqualTo(code(unknown));

    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "DELETED"))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.get("actorId")).isEqualTo(a.id().value());
    assertThat(entry.containsKey("changes")).isFalse();
    assertThat(entry.getList("fields", String.class))
        .contains("policyholder.lastName", "bankAccount.iban");
    Document created =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "CREATED"))
            .first();
    assertThat(created).isNotNull();
    assertThat(created.getList("fields", String.class)).contains("policyholder.lastName");
  }

  /** 025 FR-011: the drafts of an erroneously created mandate go with it, others stay. */
  @Test
  @DisplayName("025: Entwürfe einer Fehlanlage werden mit gelöscht")
  void removesDrafts() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String other = createMandate(a);
    DraftServiceIT.idOf(
        DraftServiceIT.save(a, DraftServiceIT.editDraft(id, 0, "{\"lastName\":\"A\"}")));
    DraftServiceIT.idOf(
        DraftServiceIT.save(a, DraftServiceIT.editDraft(other, 0, "{\"lastName\":\"B\"}")));

    assertThat(delete(a, id, 0).getResponse().getStatus()).isEqualTo(204);

    assertThat(count("mandate_drafts", new Document("mandateId", id))).isZero();
    assertThat(count("mandate_drafts", new Document("mandateId", other))).isEqualTo(1);
  }

  /** FR-020, FR-021: the number is not handed out again; the original form creates nothing. */
  @Test
  @DisplayName("Nummer nicht neu vergeben, ursprüngliche Anlage erzeugt nichts")
  void numberAndFormStayUsed() throws Exception {
    TrustedPerson a = loggedIn();
    UUID form = UUID.randomUUID();
    ObjectNode body = MandateTestData.createBody(form, MandateTestData.valid());
    MvcResult created = postJson(a, "/api/mandates", MandateTestData.json(body));
    String id = JsonPath.read(body(created), "$.id");
    delete(a, id, 0);

    MvcResult repeated = postJson(a, "/api/mandates", MandateTestData.json(body));
    String next = createMandate(a);

    assertThat(repeated.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(repeated)).isEqualTo("ALREADY_CREATED");
    assertThat(body(repeated)).doesNotContain("mandateId").doesNotContain(id);
    assertThat(JsonPath.<Integer>read(body(get(a, "/api/mandates/" + next)), "$.mandateNumber"))
        .isEqualTo(30001);
    assertThat(count("mandates", new Document())).isEqualTo(2);
  }

  /** Scenario 2: after 480 hours the deletion is rejected and recorded. */
  @Test
  @DisplayName("nach 480 Stunden → DELETION_PERIOD_EXPIRED und DELETION_REJECTED")
  void periodExpired() throws Exception {
    TrustedPerson a = loggedIn();
    String late = createMandate(a);
    String justInTime = createMandate(a);
    storeDirectly(
        late, new Document("createdAt", Date.from(clock.instant().minus(Duration.ofDays(20)))));
    storeDirectly(
        justInTime,
        new Document(
            "createdAt",
            Date.from(clock.instant().minus(Duration.ofDays(20)).plus(Duration.ofSeconds(1)))));

    MvcResult rejected = delete(a, late, 0);
    MvcResult accepted = delete(a, justInTime, 0);

    assertThat(rejected.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(rejected)).isEqualTo("DELETION_PERIOD_EXPIRED");
    assertThat(stored(late).getString("status")).isEqualTo("ACTIVE");
    assertThat(accepted.getResponse().getStatus()).isEqualTo(204);
    assertThat(count("security_events", new Document("type", "DELETION_REJECTED"))).isEqualTo(1);
  }

  /** Scenario 2: terminated and archived mandates cannot be deleted. */
  @Test
  @DisplayName("gekündigt → TERMINATED, archiviert → ARCHIVED, jeweils protokolliert")
  void terminatedOrArchived() throws Exception {
    TrustedPerson a = loggedIn();
    String terminated = createMandate(a);
    String archived = createMandate(a);
    storeDirectly(
        terminated,
        new Document(
            "termination",
            new Document("kind", "ORDINARY")
                .append("endsOn", "2026-12-31")
                .append("receivedOn", "2026-03-01")));
    storeDirectly(archived, new Document("status", "ARCHIVED"));

    MvcResult first = delete(a, terminated, 0);
    MvcResult second = delete(a, archived, 0);

    assertThat(code(first)).isEqualTo("TERMINATED");
    assertThat(code(second)).isEqualTo("ARCHIVED");
    assertThat(count("security_events", new Document("type", "DELETION_REJECTED"))).isEqualTo(2);
    assertThat(count("mandates", new Document("status", "DELETED"))).isZero();
  }

  /** Scenario 3: a foreign mandate gives the answer of a missing one. */
  @Test
  @DisplayName("fremdes Mandat: Antwort wie nicht vorhanden, nichts gelöscht")
  void foreign() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);

    MvcResult result = delete(a, foreign, 0);

    assertThat(result.getResponse().getStatus()).isEqualTo(404);
    assertThat(stored(foreign).getString("status")).isEqualTo("ACTIVE");
  }

  /**
   * FR-072: without explicit confirmation nothing is deleted.
   *
   * @param body the body without valid confirmation
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"version\":0}",
        "{\"version\":0,\"confirmed\":false}",
        "{\"version\":0,\"confirmed\":\"true\"}"
      })
  @DisplayName("ohne confirmed: true → 400, keine Änderung")
  void requiresConfirmation(String body) throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = postJson(a, "/api/mandates/" + id + "/deletion", body);

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(stored(id).getString("status")).isEqualTo("ACTIVE");
  }

  /** Earlier change log values become unreadable together with the key (FR-067, SC-019). */
  @Test
  @DisplayName("auch Werte früherer Änderungen werden mit dem Schlüssel unlesbar")
  void earlierValuesUnreadable() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    ObjectNode change = JsonMapper.builder().build().createObjectNode().put("version", 0);
    change.set("content", JsonMapper.builder().build().valueToTree(MandateTestData.valid()));
    ((ObjectNode) change.get("content")).put("publicNote", "geändert");
    a.browser()
        .send(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/mandates/" + id)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(MandateTestData.json(change)));

    assertThat(delete(a, id, 1).getResponse().getStatus()).isEqualTo(204);

    List<Document> withValues =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("changes", new Document("$exists", true)))
            .into(new java.util.ArrayList<>());
    assertThat(withValues).hasSize(2);
    assertThat(stored(id).containsKey("dataKey")).isFalse();
  }
}
