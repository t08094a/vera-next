package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Saving, reading and marking drafts of the mandate forms (025 US1, FR-002, FR-003, FR-007, FR-008,
 * FR-010, FR-017; contracts/api.md).
 */
class DraftServiceIT extends MandateIntegrationTest {

  /** A value that must never appear in plain text outside the answer to its owner. */
  private static final String MARKER = "Entwurfsmarker4711";

  /**
   * Saves a draft.
   *
   * @param person the person
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  static MvcResult save(TrustedPerson person, String json) throws Exception {
    return person
        .browser()
        .send(put("/api/drafts").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  /**
   * Body of a draft of the edit form of a mandate.
   *
   * @param mandateId the mandate
   * @param baseVersion the version the input is based on
   * @param values the values as JSON object
   * @return the body
   */
  static String editDraft(String mandateId, long baseVersion, String values) {
    return "{\"form\":\"MANDATE_EDIT\",\"mandateId\":\""
        + mandateId
        + "\",\"baseVersion\":"
        + baseVersion
        + ",\"values\":"
        + values
        + "}";
  }

  /**
   * Marks a draft as saved.
   *
   * @param person the person
   * @param id the draft
   * @param json the body, or null without one
   * @return the result
   * @throws Exception if the request fails
   */
  static MvcResult saved(TrustedPerson person, String id, String json) throws Exception {
    return person
        .browser()
        .send(
            post("/api/drafts/" + id + "/saved")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
  }

  /**
   * The ID in the answer of a save.
   *
   * @param result the answer
   * @return the draft ID
   * @throws Exception if reading fails
   */
  static String idOf(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return JsonPath.read(body(result), "$.id");
  }

  /** A draft is saved encrypted and read back with its values; the mandate stays unchanged. */
  @Test
  @DisplayName("Sichern und Lesen; verschlüsselt; Mandat und Protokoll unverändert")
  void savesAndReads() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    long changeLog = count("change_log", new Document());

    String id =
        idOf(
            save(
                person,
                editDraft(
                    mandate,
                    0,
                    "{\"lastName\":\""
                        + MARKER
                        + "\",\"iban\":\"DE12 34\",\"directDebit\":true,"
                        + "\"publicNote\":\"Zeile 1\\nZeile 2\"}")));

    String draft = body(get(person, "/api/drafts/" + id));
    assertThat((String) JsonPath.read(draft, "$.values.lastName")).isEqualTo(MARKER);
    assertThat((String) JsonPath.read(draft, "$.values.iban")).isEqualTo("DE12 34");
    assertThat((Boolean) JsonPath.read(draft, "$.values.directDebit")).isTrue();
    assertThat((String) JsonPath.read(draft, "$.state")).isEqualTo("OPEN");
    assertThat((String) JsonPath.read(draft, "$.form")).isEqualTo("MANDATE_EDIT");
    assertThat((Boolean) JsonPath.read(draft, "$.mandateChanged")).isFalse();
    Document stored = mongo.getCollection("mandate_drafts").find().first();
    assertThat(stored).isNotNull();
    assertThat(
            new String(stored.get("values", Binary.class).getData(), StandardCharsets.ISO_8859_1))
        .doesNotContain(MARKER);
    assertThat(stored.toJson()).doesNotContain(MARKER);
    assertThat(versionOf(person, mandate)).isZero();
    assertThat(count("change_log", new Document())).isEqualTo(changeLog);
  }

  /** One draft per target: a second save replaces it; another target gets its own (FR-003). */
  @Test
  @DisplayName("ein Entwurf je Ziel; zuletzt gesichert gilt")
  void onePerTarget() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);

    String first = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));
    String second = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"B\"}")));
    String position =
        idOf(
            save(
                person,
                "{\"form\":\"POSITION\",\"mandateId\":\""
                    + mandate
                    + "\",\"baseVersion\":0,\"values\":{\"title\":\"Pflug\"}}"));

    assertThat(second).isEqualTo(first);
    assertThat(position).isNotEqualTo(first);
    assertThat(
            (String) JsonPath.read(body(get(person, "/api/drafts/" + first)), "$.values.lastName"))
        .isEqualTo("B");
    assertThat(count("mandate_drafts", new Document())).isEqualTo(2);
  }

  /**
   * The version of the mandate stays until the form is saved, so changes in between are shown at
   * every continuation; {@code saved} sets SAVED and the next save OPEN again (FR-007, FR-008).
   */
  @Test
  @DisplayName("Stand des Mandats bleibt bis zum Speichern; saved setzt SAVED")
  void baseVersionUntilSaved() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));
    addGeneralPosition(person, mandate, 0, "deadStock", "100.00");

    String changed = body(get(person, "/api/drafts/" + id));
    assertThat((Boolean) JsonPath.read(changed, "$.mandateChanged")).isTrue();
    save(person, editDraft(mandate, 1, "{\"lastName\":\"B\"}"));
    String still = body(get(person, "/api/drafts/" + id));
    assertThat((Boolean) JsonPath.read(still, "$.mandateChanged")).isTrue();
    assertThat(((Number) JsonPath.read(still, "$.baseVersion")).longValue()).isZero();

    assertThat(saved(person, id, "{}").getResponse().getStatus()).isEqualTo(204);
    String afterSave = body(get(person, "/api/drafts/" + id));
    assertThat((String) JsonPath.read(afterSave, "$.state")).isEqualTo("SAVED");
    assertThat((Boolean) JsonPath.read(afterSave, "$.mandateChanged")).isFalse();

    save(person, editDraft(mandate, 1, "{\"lastName\":\"C\"}"));
    assertThat((String) JsonPath.read(body(get(person, "/api/drafts/" + id)), "$.state"))
        .isEqualTo("OPEN");
    assertThat(count("mandate_drafts", new Document())).isEqualTo(1);
  }

  /** After saving a new mandate its draft belongs to it; a further new mandate gets a new draft. */
  @Test
  @DisplayName("Bindung nach dem Anlegen eines Mandats; Platz für ein neues frei")
  void bindsNewMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String id =
        idOf(save(person, "{\"form\":\"MANDATE_CREATE\",\"values\":{\"lastName\":\"Neu\"}}"));
    String mandate = createMandate(person);

    assertThat(saved(person, id, "{\"mandateId\":\"" + mandate + "\"}").getResponse().getStatus())
        .isEqualTo(204);

    String bound = body(get(person, "/api/drafts/" + id));
    assertThat((String) JsonPath.read(bound, "$.form")).isEqualTo("MANDATE_EDIT");
    assertThat((String) JsonPath.read(bound, "$.mandateId")).isEqualTo(mandate);
    assertThat((String) JsonPath.read(bound, "$.state")).isEqualTo("SAVED");
    Document stored = mongo.getCollection("mandate_drafts").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getDate("boundAt")).isNotNull();
    String next =
        idOf(save(person, "{\"form\":\"MANDATE_CREATE\",\"values\":{\"lastName\":\"Noch eins\"}}"));
    assertThat(next).isNotEqualTo(id);
  }

  /** A new position is bound to the created position; an object of no mandate is refused. */
  @Test
  @DisplayName("Bindung nach dem Anlegen einer Position; fremdes Objekt abgewiesen")
  void bindsNewPosition() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id =
        idOf(
            save(
                person,
                "{\"form\":\"POSITION\",\"mandateId\":\""
                    + mandate
                    + "\",\"baseVersion\":0,\"values\":{\"title\":\"Pflug\"}}"));
    String position = addGeneralPosition(person, mandate, 0, "deadStock", "10.00");

    assertThat(
            saved(
                    person,
                    id,
                    "{\"mandateId\":\"" + mandate + "\",\"objectId\":\"ZZZZZZZZZZZZZZZZZZZZZZ\"}")
                .getResponse()
                .getStatus())
        .isEqualTo(404);
    assertThat(
            saved(
                    person,
                    id,
                    "{\"mandateId\":\"" + mandate + "\",\"objectId\":\"" + position + "\"}")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat((String) JsonPath.read(body(get(person, "/api/drafts/" + id)), "$.objectId"))
        .isEqualTo(position);
  }

  /** More than 500 drafts are refused; replacing an existing one stays possible (FR-010). */
  @Test
  @DisplayName("mehr als 500 Entwürfe abgewiesen; Ersetzen bleibt möglich")
  void atMost500() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String own = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));
    Document template = mongo.getCollection("mandate_drafts").find().first();
    assertThat(template).isNotNull();
    for (int i = 1; i < 500; i++) {
      Document copy = new Document(template);
      copy.put("_id", "seed" + i);
      copy.put("targetKey", "POSITION/" + mandate + "/seed" + i);
      mongo.getCollection("mandate_drafts").insertOne(copy);
    }

    MvcResult refused =
        save(
            person,
            "{\"form\":\"POSITION\",\"mandateId\":\""
                + mandate
                + "\",\"baseVersion\":0,\"values\":{\"title\":\"x\"}}");

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(refused)).contains("TOO_MANY_DRAFTS");
    assertThat(idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"B\"}")))).isEqualTo(own);
  }

  /** The 1,201st save of an hour is refused and recorded (FR-010). */
  @Test
  @DisplayName("Nutzungsgrenze 1.200 Sicherungen je Stunde")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    Instant now = clock.instant();
    long hour = now.getEpochSecond() / 3600;
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", person.id().value() + ":DRAFT_SAVE:H" + hour)
                .append("count", 1200)
                .append("expireAt", Date.from(now.plusSeconds(7200))));

    MvcResult refused = save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}"));

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(count("mandate_drafts", new Document())).isZero();
    assertThat(count("security_events", new Document("type", "USAGE_LIMIT_EXCEEDED"))).isEqualTo(1);
  }

  /** A draft of an archived mandate is refused like a change of it. */
  @Test
  @DisplayName("archiviertes Mandat: 409 ARCHIVED")
  void archived() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    storeDirectly(mandate, new Document("status", "ARCHIVED"));

    MvcResult refused = save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}"));

    assertThat(refused.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(refused)).contains("ARCHIVED");
  }

  /**
   * A refused check answers 422 without values; the event is recorded at most once per target and
   * hour, so saving while typing cannot flood the log (FR-010).
   */
  @Test
  @DisplayName("abgewiesene Prüfung: 422, Ereignis höchstens einmal je Ziel und Stunde")
  void rejectedInput() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);

    MvcResult first = save(person, editDraft(mandate, 0, "{\"" + MARKER + "\":\"x\"}"));
    MvcResult second = save(person, editDraft(mandate, 0, "{\"lastName\":\"a\\u0007b\"}"));
    save(
        person,
        "{\"form\":\"POSITION\",\"mandateId\":\""
            + mandate
            + "\",\"baseVersion\":0,\"values\":{\"title\":12}}");

    assertThat(first.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(first)).contains("UNKNOWN_FIELD").doesNotContain(MARKER);
    assertThat(second.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(second)).contains("values.lastName").contains("INVALID_CHARACTERS");
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED"))).isEqualTo(2);
    assertThat(count("mandate_drafts", new Document())).isZero();
  }

  /** Missing or superfluous mandate and object are field errors. */
  @Test
  @DisplayName("Mandat fehlt oder ist überflüssig: Feldfehler")
  void targetRules() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult missing = save(person, "{\"form\":\"MANDATE_EDIT\",\"values\":{}}");
    MvcResult superfluous =
        save(
            person,
            "{\"form\":\"MANDATE_CREATE\",\"mandateId\":\"AAAAAAAAAAAAAAAAAAAAAB\",\"values\":{}}");

    assertThat(missing.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(missing)).contains("mandateId").contains("REQUIRED");
    assertThat(superfluous.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(superfluous)).contains("NOT_ALLOWED");
  }

  /**
   * The list shows the own drafts newest first with number, name, subject and state; a new mandate
   * shows the entered name and its unchanged days (US2, FR-006).
   */
  @Test
  @DisplayName("Liste: neueste zuerst, Nummer, Name, Gegenstand, Zustand; neues Mandat mit Tagen")
  void lists() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String position = addGeneralPosition(person, mandate, 0, "deadStock", "10.00");
    String create =
        idOf(
            save(
                person,
                "{\"form\":\"MANDATE_CREATE\",\"values\":{\"company\":\" Huber GbR \",\"firstName\":\"Hans\",\"lastName\":\" \"}}"));
    clock.advance(java.time.Duration.ofDays(2));
    person = logInAgain(person);
    String edit =
        idOf(
            save(
                person,
                "{\"form\":\"POSITION\",\"mandateId\":\""
                    + mandate
                    + "\",\"objectId\":\""
                    + position
                    + "\",\"baseVersion\":1,\"values\":{\"title\":\"x\"}}"));

    String list = body(get(person, "/api/drafts"));

    assertThat(JsonPath.<java.util.List<String>>read(list, "$.drafts[*].id"))
        .containsExactly(edit, create);
    assertThat((Integer) JsonPath.read(list, "$.drafts[0].mandateNumber"))
        .isGreaterThanOrEqualTo(30000);
    assertThat((String) JsonPath.read(list, "$.drafts[0].subject")).isEqualTo("Testposition");
    assertThat((String) JsonPath.read(list, "$.drafts[0].state")).isEqualTo("OPEN");
    assertThat(JsonPath.<Object>read(list, "$.drafts[0].unchangedDays")).isNull();
    assertThat((String) JsonPath.read(list, "$.drafts[1].policyholder"))
        .isEqualTo("Huber GbR, Hans");
    assertThat((Integer) JsonPath.read(list, "$.drafts[1].unchangedDays")).isEqualTo(2);
    String count = body(get(person, "/api/drafts/count"));
    assertThat((Integer) JsonPath.read(count, "$.count")).isEqualTo(2);
    assertThat((Integer) JsonPath.read(count, "$.newMandates")).isEqualTo(1);
    assertThat((Integer) JsonPath.read(count, "$.open")).isEqualTo(2);
    saved(person, edit, "{}");
    assertThat((Integer) JsonPath.read(body(get(person, "/api/drafts/count")), "$.open"))
        .isEqualTo(1);
    Document stored =
        mongo.getCollection("mandate_drafts").find(new Document("_id", create)).first();
    assertThat(stored).isNotNull();
    assertThat(stored.toJson()).doesNotContain("Hof Neu");
  }

  /** Deleting removes exactly this draft; the others stay; a second delete is 404 (FR-006). */
  @Test
  @DisplayName("Löschen entfernt genau diesen Entwurf; erneut 404")
  void deletesOne() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String one = idOf(save(person, editDraft(mandate, 0, "{\"lastName\":\"A\"}")));
    String other =
        idOf(save(person, "{\"form\":\"MANDATE_CREATE\",\"values\":{\"lastName\":\"B\"}}"));

    MvcResult deleted =
        person
            .browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                    "/api/drafts/" + one));
    MvcResult again =
        person
            .browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                    "/api/drafts/" + one));

    assertThat(deleted.getResponse().getStatus()).isEqualTo(204);
    assertThat(again.getResponse().getStatus()).isEqualTo(404);
    assertThat(count("mandate_drafts", new Document("_id", other))).isEqualTo(1);
    assertThat(count("mandate_drafts", new Document())).isEqualTo(1);
    assertThat(count("change_log", new Document("subjectId", one))).isZero();
  }

  /**
   * Random mandate IDs do not create new targets for the throttle: the event comes once per form
   * and hour, and every refused save counts against the usage limit (code review 025).
   */
  @Test
  @DisplayName("zufällige Mandats-IDs: Ereignis einmal je Formular, Versuche zählen zur Grenze")
  void refusalsBounded() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 5; i++) {
      String random = "R" + "x".repeat(19) + String.format("%02d", i);
      assertThat(save(person, editDraft(random, 0, "{\"lastName\":1}")).getResponse().getStatus())
          .isEqualTo(422);
    }

    assertThat(count("security_events", new Document("type", "INPUT_REJECTED"))).isEqualTo(1);
    Document counter =
        mongo.getCollection("usage_limits").find(new Document("kind", "DRAFT_SAVE")).first();
    assertThat(counter).isNotNull();
    assertThat(counter.get("count", Number.class).intValue()).isEqualTo(5);
  }

  /** Refused accesses to drafts count against the usage limit, beyond it 429 (code review 025). */
  @Test
  @DisplayName("abgewiesene Zugriffe zählen zur Nutzungsgrenze")
  void refusedAccessesCount() throws Exception {
    TrustedPerson person = loggedIn();
    Instant now = clock.instant();
    long hour = now.getEpochSecond() / 3600;
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", person.id().value() + ":DRAFT_SAVE:H" + hour)
                .append("count", 1200)
                .append("expireAt", Date.from(now.plusSeconds(7200))));

    MvcResult refused = get(person, "/api/drafts/ZZZZZZZZZZZZZZZZZZZZZZ");

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(count("security_events", new Document("type", "DRAFT_NOT_ACCESSIBLE"))).isZero();
  }
}
