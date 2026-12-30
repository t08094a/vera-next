package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Evaluation of the positions without a template and their assignment (048 US3, US4). */
class OtherPositionsIT extends ProposalIntegrationTest {

  private static final String ASSIGN = OTHER + "/assignments";
  private static final String REMOVE = OTHER + "/assignment-removals";
  private static final String STORED = "position_assignments";
  private static final String PLOUGH = "Pflug_AAAAAAAAAAAAAAAA";
  private static final String WITHDRAWN = "Egge_BBBBBBBBBBBBBBBBB";

  /** Equal titles make one row over all persons; similar ones stand together (FR-014, FR-015). */
  @Test
  @DisplayName("Zeilen über alle Mandate mit Häufigkeit und Beträgen, ähnliche beieinander")
  void evaluates() throws Exception {
    TrustedPerson first = loggedIn();
    TrustedPerson second = loggedIn();
    String mandate = createMandate(first);
    added(first, mandate, position("Güllefass").put("amount", "2000").put("quantity", "2"));
    added(first, mandate, position("Aufsitzmäher"));
    added(first, mandate, position("Gülefass"));
    String other = createMandate(second);
    added(second, other, position("GUELLE-FASS"));
    added(second, other, position("Güllefass").put("amount", "500"));

    JsonNode answer = json(get(manager(), OTHER));

    assertThat(answer.path("mandates").asInt()).isEqualTo(2);
    assertThat(answer.path("unreadable").asInt()).isZero();
    assertThat(answer.path("totalRows").asInt()).isEqualTo(3);
    JsonNode rows = answer.path("rows");
    assertThat(titles(rows)).containsExactly("Güllefass", "Gülefass", "Aufsitzmäher");
    JsonNode barrel = rows.path(0);
    assertThat(barrel.path("count").asInt()).isEqualTo(3);
    assertThat(barrel.path("total").asString()).isEqualTo("5500.00");
    assertThat(barrel.path("smallest").asString()).isEqualTo("500.00");
    assertThat(barrel.path("largest").asString()).isEqualTo("4000.00");
    assertThat(barrel.path("cluster")).isEqualTo(rows.path(1).path("cluster"));
    assertThat(barrel.path("cluster").asInt()).isEqualTo(1);
    assertThat(rows.path(2).has("cluster")).isFalse();
  }

  /** Nothing leads back to a mandate or person (FR-016, SC-006, T-S2). */
  @Test
  @DisplayName("die Auswertung nennt weder Mandat noch Position noch Person")
  void withoutReferences() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id =
        added(
            person,
            mandate,
            position("Güllefass").put("internalNote", "Geheime Notiz").put("description", "Hof 7"));

    String answer = body(get(manager(), OTHER));

    assertThat(answer)
        .doesNotContain(mandate, id, person.username(), "Geheime Notiz", "Hof 7", "mandateId");
    assertThat(JSON.readTree(answer).path("rows").path(0).propertyNames())
        .containsExactlyInAnyOrder(
            "insuredSum", "key", "title", "count", "total", "smallest", "largest");
  }

  /** Only deciders evaluate and assign (FR-005, T-S1). */
  @Test
  @DisplayName("Schreibkraft und Vertrauensperson: abgewiesen, ohne Protokoll")
  void onlyDeciders() throws Exception {
    for (TrustedPerson refused : List.of(loggedIn(), withRoles("OFFICE_CLERK"))) {
      refused(get(refused, OTHER), 403);
      refused(send(refused, ASSIGN, assignment(PLOUGH, "x")), 403);
      refused(send(refused, REMOVE, removal(PLOUGH, "x")), 403);
    }
    assertThat(count("security_events", new Document("type", "OTHER_POSITIONS_READ"))).isZero();
    json(get(withRoles("ADMINISTRATOR"), OTHER));
  }

  /** Every evaluation is recorded with the number of mandates (FR-023). */
  @Test
  @DisplayName("jede Auswertung steht mit Konto und Zahl der Mandate im Protokoll")
  void recordsTheRead() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);
    TrustedPerson manager = manager();

    json(get(manager, OTHER));

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "OTHER_POSITIONS_READ"))
            .first();
    assertThat(event).isNotNull().containsEntry("userId", manager.id().value());
    assertThat(event.get("details", Document.class)).containsEntry("count", "1");
    assertThat(event).doesNotContainKey("subjectIds");
  }

  /** At most 60 evaluations in ten minutes (FR-024). */
  @Test
  @DisplayName("höchstens 60 Auswertungen je 10 Minuten")
  void limitsEvaluations() throws Exception {
    TrustedPerson manager = manager();
    for (int i = 0; i < 60; i++) {
      assertThat(json(get(manager, OTHER)).path("rows")).isEmpty();
    }

    refused(get(manager, OTHER), 429, "USAGE_LIMIT_EXCEEDED");
  }

  /** An assignment changes no mandate and no open form (FR-017, FR-018, SC-003, T-S5). */
  @Test
  @DisplayName("zwei Zeilen zuordnen: Mandate unverändert, offenes Formular bleibt gültig")
  void mandatesUnchanged() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id = added(person, mandate, position("Pflug alt"));
    added(person, mandate, position("Pflüge"));
    closeVersion(person, mandate);
    openVersion(person, mandate);
    added(person, mandate, position("Bleibt frei"));
    Document mandateBefore = stored("mandates", mandate);
    long versions = count("mandate_versions", new Document());
    long version = versionOf(person, mandate);
    TrustedPerson manager = manager();

    JsonNode answer = json(send(manager, ASSIGN, assignment(PLOUGH, "pflugalt", "pfluege")));

    assertThat(answer.path("assigned").asInt()).isEqualTo(2);
    assertThat(stored("mandates", mandate)).isEqualTo(mandateBefore);
    assertThat(count("mandate_versions", new Document())).isEqualTo(versions);
    assertThat(titles(json(get(manager, OTHER)).path("rows"))).containsExactly("Bleibt frei");
    JsonNode assigned = json(get(manager, OTHER + "?assigned=true")).path("rows");
    assertThat(titles(assigned)).containsExactly("Pflug alt", "Pflüge");
    assertThat(assigned.path(0).path("templateTitle").asString()).isEqualTo("Pflug");
    assertThat(assigned.path(0).path("templateId").asString()).isEqualTo(PLOUGH);
    assertThat(
            json(get(person, "/api/mandates/" + mandate + "/positions/" + id + "/template"))
                .path("templateId")
                .asString())
        .isEqualTo(PLOUGH);
    assertThat(history().getFirst())
        .containsEntry("action", "POSITIONS_ASSIGNED")
        .containsEntry("title", "Pflug")
        .containsEntry("count", 2);
    assertThat(recordedActions()).containsExactly("POSITIONS_ASSIGNED");
    // The form was open before the assignment and is stored with the version it knew.
    json(
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put("/api/mandates/" + mandate + "/positions/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        JSON.createObjectNode()
                            .put("version", version)
                            .set("position", position("Pflug alt").put("amount", "1500"))
                            .toString())));
  }

  /** A new template can be created with the assignment (FR-017). */
  @Test
  @DisplayName("mit neuer Vorlage zuordnen: beides gemeinsam, beides im Verlauf")
  void assignsToNewTemplate() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    TrustedPerson person = loggedIn();
    added(person, createMandate(person), position("Güllefass"));
    TrustedPerson manager = manager();

    refused(send(manager, ASSIGN, withTemplate("PFLUG", "guellefass")), 422, "template.title");
    refused(send(manager, ASSIGN, withTemplate("", "guellefass")), 422, "template.title");
    refused(send(manager, ASSIGN, withTemplate("Neu", "gibtesnicht")), 409, "NO_FREE_POSITIONS");
    assertThat(count("position_templates", new Document())).isEqualTo(1);
    json(send(manager, ASSIGN, withTemplate("Güllefass", "guellefass")));

    assertThat(count("position_templates", new Document())).isEqualTo(2);
    assertThat(recordedActions()).containsExactlyInAnyOrder("CREATED", "POSITIONS_ASSIGNED");
    assertThat(history())
        .extracting(entry -> entry.getString("action"))
        .containsExactlyInAnyOrder("CREATED", "POSITIONS_ASSIGNED");
  }

  /** If a row has no free position any more, nothing is assigned (research R5). */
  @Test
  @DisplayName("eine Zeile ohne freie Position: nichts zugeordnet")
  void allRowsOrNone() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    TrustedPerson person = loggedIn();
    added(person, createMandate(person), position("Güllefass"));

    refused(
        send(manager(), ASSIGN, assignment(PLOUGH, "guellefass", "verschwunden")),
        409,
        "NO_FREE_POSITIONS");

    assertThat(count(STORED, new Document())).isZero();
    assertThat(history()).isEmpty();
  }

  /** Every input is checked (FR-017, FR-024). */
  @Test
  @DisplayName("fehlende, zu viele und widersprüchliche Angaben: 422")
  void checksInput() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    storeTemplate(WITHDRAWN, "Egge", false);
    TrustedPerson manager = manager();
    ObjectNode both = assignment(PLOUGH, "x");
    both.set("template", withTemplate("Neu", "x").path("template"));
    ObjectNode neither = assignment(PLOUGH, "x");
    neither.remove("templateId");
    ObjectNode otherSum = assignment(PLOUGH, "x");
    ((ObjectNode) otherSum.path("rows").path(0)).put("insuredSum", "livestock");
    String[] tooMany = new String[101];
    java.util.Arrays.setAll(tooMany, i -> "k" + i);

    refused(send(manager, ASSIGN, assignment(PLOUGH)), 422, "rows", "REQUIRED");
    refused(send(manager, ASSIGN, assignment(PLOUGH, " ")), 422, "rows", "REQUIRED");
    refused(send(manager, ASSIGN, assignment(PLOUGH, "x".repeat(801))), 422, "rows", "TOO_LONG");
    refused(send(manager, ASSIGN, assignment(PLOUGH, tooMany)), 422, "rows", "TOO_MANY");
    refused(send(manager, ASSIGN, both), 422, "templateId", "NOT_ALLOWED");
    refused(send(manager, ASSIGN, neither), 422, "templateId", "REQUIRED");
    refused(send(manager, ASSIGN, otherSum), 422, "rows", "SUM_MISMATCH");
    refused(send(manager, ASSIGN, assignment(WITHDRAWN, "x")), 422, "templateId", "UNKNOWN");
    refused(send(manager, REMOVE, JSON.createObjectNode()), 422, "row", "REQUIRED");
    refused(send(manager, REMOVE, removal("x", "x")), 422, "templateId", "UNKNOWN");
    assertThat(count(STORED, new Document())).isZero();
  }

  /** Removing the assignments of a row makes its positions free again (FR-020). */
  @Test
  @DisplayName("Zuordnung aufheben: Positionen wieder frei, im Verlauf")
  void removesAssignments() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    added(person, mandate, position("Pflug alt"));
    added(person, mandate, position("Pflug neu"));
    TrustedPerson manager = manager();
    json(send(manager, ASSIGN, assignment(PLOUGH, "pflugalt", "pflugneu")));

    JsonNode answer = json(send(manager, REMOVE, removal(PLOUGH, "pflugalt")));

    assertThat(answer.path("removed").asInt()).isEqualTo(1);
    assertThat(titles(json(get(manager, OTHER)).path("rows"))).containsExactly("Pflug alt");
    assertThat(history().getFirst())
        .containsEntry("action", "ASSIGNMENTS_REMOVED")
        .containsEntry("title", "Pflug")
        .containsEntry("count", 1);
    refused(send(manager, REMOVE, removal(PLOUGH, "pflugalt")), 409, "NO_ASSIGNED_POSITIONS");
  }

  /**
   * Reads a stored document.
   *
   * @param collection the collection
   * @param id the ID
   * @return the document
   */
  private Document stored(String collection, String id) {
    return java.util.Objects.requireNonNull(
        mongo.getCollection(collection).find(new Document("_id", id)).first());
  }

  /**
   * The titles of rows.
   *
   * @param rows the rows
   * @return the titles in order
   */
  private static List<String> titles(JsonNode rows) {
    return rows.valueStream().map(row -> row.path("title").asString()).toList();
  }

  /**
   * Assigns rows of the dead stock to a template.
   *
   * @param templateId the template
   * @param keys the keys of the rows
   * @return the body
   */
  private static ObjectNode assignment(String templateId, String... keys) {
    ObjectNode body = JSON.createObjectNode().put("templateId", templateId);
    ArrayNode rows = body.putArray("rows");
    for (String key : keys) {
      rows.addObject().put("insuredSum", "deadStock").put("key", key);
    }
    return body;
  }

  /**
   * Assigns rows of the dead stock to a new template.
   *
   * @param title the title of the template
   * @param keys the keys of the rows
   * @return the body
   */
  private static ObjectNode withTemplate(String title, String... keys) {
    ObjectNode body = assignment(PLOUGH, keys);
    body.remove("templateId");
    body.putObject("template")
        .put("insuredSum", "deadStock")
        .put("title", title)
        .put("kind", "GENERAL");
    return body;
  }

  /**
   * Removes the assignments of a row of the dead stock.
   *
   * @param templateId the template
   * @param key the key of the row
   * @return the body
   */
  private static ObjectNode removal(String templateId, String key) {
    ObjectNode body = JSON.createObjectNode().put("templateId", templateId);
    body.putObject("row").put("insuredSum", "deadStock").put("key", key);
    return body;
  }
}
