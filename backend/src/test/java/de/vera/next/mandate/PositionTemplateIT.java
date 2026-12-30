package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** A position remembers the template it was made from (037 US1, FR-008 to FR-011, FR-013). */
class PositionTemplateIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String TEMPLATES = "position_templates";
  private static final String PLOUGH = "Pflug_AAAAAAAAAAAAAAAA";
  private static final String WITHDRAWN = "Egge_BBBBBBBBBBBBBBBBB";
  private static final String UNKNOWN = "Nichts_CCCCCCCCCCCCCCC";

  @Autowired private MandateExport export;

  /** Every test starts with a valid and a withdrawn template. */
  @BeforeEach
  void storeTemplates() {
    storeTemplate(PLOUGH, "Pflug", true);
    storeTemplate(WITHDRAWN, "Egge", false);
  }

  /**
   * Die Position merkt sich ihre Vorlage, auch eine zurückgezogene; eine freie Position hat keine.
   */
  @Test
  @DisplayName("die Position merkt sich ihre Vorlage, auch eine inzwischen zurückgezogene")
  void positionRemembersItsTemplate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);

    JsonNode plough = position(add(person, id, 0, PLOUGH, "Pflug 4-scharig"), "Pflug 4-scharig");
    JsonNode harrow = position(add(person, id, 1, WITHDRAWN, "Egge alt"), "Egge alt");
    JsonNode free = position(add(person, id, 2, null, "Sonstiges Gerät"), "Sonstiges Gerät");

    assertThat(plough.path("templateId").asString()).isEqualTo(PLOUGH);
    assertThat(harrow.path("templateId").asString()).isEqualTo(WITHDRAWN);
    assertThat(free.path("templateId").isNull()).isTrue();
  }

  /** Eine erfundene oder falsch geformte Vorlage wird beim Anlegen abgelehnt. */
  @Test
  @DisplayName("erfundene oder falsch geformte Vorlage: 422, nichts gespeichert")
  void refusesUnknownTemplates() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);

    refused(add(person, id, 0, UNKNOWN, "Pflug"), "UNKNOWN");
    refused(add(person, id, 0, "{\"$ne\":1}", "Pflug"), "FORMAT");
    refused(add(person, id, 0, "x".repeat(5000), "Pflug"), "FORMAT");
    assertThat(versionOf(person, id)).isZero();
  }

  /** Ändern behält die Herkunft; sie lässt sich weder tauschen noch nachtragen. */
  @Test
  @DisplayName("Ändern behält die Herkunft; Tauschen und Nachtragen sind nicht erlaubt")
  void changeKeepsTheTemplate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String made = position(add(person, id, 0, PLOUGH, "Pflug"), "Pflug").path("id").asString();
    String free = position(add(person, id, 1, null, "Frei"), "Frei").path("id").asString();

    JsonNode without = position(change(person, id, made, 2, null, "Pflug neu"), "Pflug neu");
    JsonNode same = position(change(person, id, made, 3, PLOUGH, "Pflug rot"), "Pflug rot");

    assertThat(without.path("templateId").asString()).isEqualTo(PLOUGH);
    assertThat(same.path("templateId").asString()).isEqualTo(PLOUGH);
    refused(change(person, id, made, 4, WITHDRAWN, "Pflug"), "NOT_ALLOWED");
    refused(change(person, id, free, 4, PLOUGH, "Frei"), "NOT_ALLOWED");
    refused(change(person, id, made, 4, "kurz", "Pflug"), "FORMAT");
    assertThat(versionOf(person, id)).isEqualTo(4);
  }

  /** Eine Änderung am Katalog lässt Mandat, Version und Position gleich (FR-013). */
  @Test
  @DisplayName("Änderung am Katalog lässt Mandat und Version gleich")
  void catalogChangeLeavesMandatesAlone() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    add(person, id, 0, PLOUGH, "Pflug");
    String before = body(get(person, "/api/mandates/" + id));

    mongo.updateFirst(
        Query.query(Criteria.where("_id").is(PLOUGH)),
        new Update().set("title", "Drehpflug").set("active", false).set("kind", "GENERAL"),
        TEMPLATES);
    clock.advance(Duration.ofMinutes(1));

    assertThat(body(get(person, "/api/mandates/" + id))).isEqualTo(before);
  }

  /** Der Vollexport nennt den heutigen Titel der Vorlage, der Export für die Behörde nichts. */
  @Test
  @DisplayName("Vollexport nennt den Titel der Vorlage, Export für die Finanzbehörde nicht")
  void exportNamesTheTemplate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String made =
        position(add(person, id, 0, PLOUGH, "Mein Gerät"), "Mein Gerät").path("id").asString();
    closeVersion(person, id);

    ExportedMandate full = exported(ExportKind.FULL);
    ExportedMandate audit = exported(ExportKind.TAX_AUDIT);

    assertThat(full.values())
        .containsEntry("positions." + made + ".template", "Pflug")
        .doesNotContainKey("positions." + made + ".templateId");
    assertThat(audit.values().keySet()).noneMatch(field -> field.contains("template"));
    assertThat(audit.history()).noneMatch(change -> change.field().contains("template"));
  }

  /** Der Vollexport nennt auch die später zugeordnete Vorlage, die Behörde nicht (048 FR-021). */
  @Test
  @DisplayName("048: Vollexport nennt die zugeordnete Vorlage, Export für die Finanzbehörde nicht")
  void exportNamesTheAssignedTemplate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String free =
        position(add(person, id, 0, null, "Mein Gerät"), "Mein Gerät").path("id").asString();
    closeVersion(person, id);
    mongo.insert(
        new Document("_id", free).append("mandateId", id).append("templateId", PLOUGH),
        "position_assignments");

    assertThat(exported(ExportKind.FULL).values())
        .containsEntry("positions." + free + ".template", "Pflug");
    assertThat(exported(ExportKind.TAX_AUDIT).values().keySet())
        .noneMatch(field -> field.contains("template"));
  }

  /**
   * Stores a template directly.
   *
   * @param id the ID
   * @param title the title
   * @param active whether it is offered
   */
  private void storeTemplate(String id, String title, boolean active) {
    mongo.insert(
        new Document("_id", id)
            .append("insuredSum", "deadStock")
            .append("title", title)
            .append("kind", "GENERAL")
            .append("active", active)
            .append("version", 1L)
            .append("updatedAt", Date.from(clock.instant())),
        TEMPLATES);
  }

  /**
   * Adds a position.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version
   * @param template the template, or {@code null}
   * @param title the title
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult add(
      TrustedPerson person, String id, long version, @Nullable String template, String title)
      throws Exception {
    return postJson(
        person, "/api/mandates/" + id + "/positions", request(version, template, title));
  }

  /**
   * Changes a position.
   *
   * @param person the owner
   * @param id the mandate
   * @param position the position
   * @param version the version
   * @param template the template, or {@code null}
   * @param title the title
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(
      TrustedPerson person,
      String id,
      String position,
      long version,
      @Nullable String template,
      String title)
      throws Exception {
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/positions/" + position)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request(version, template, title)));
  }

  /**
   * The body of a request.
   *
   * @param version the version
   * @param template the template, or {@code null}
   * @param title the title
   * @return the JSON
   */
  private static String request(long version, @Nullable String template, String title) {
    ObjectNode position =
        JSON.createObjectNode()
            .put("kind", "GENERAL")
            .put("insuredSum", "deadStock")
            .put("title", title)
            .put("amount", "5000")
            .put("quantity", "1");
    if (template != null) {
      position.put("templateId", template);
    }
    return JSON.createObjectNode().put("version", version).set("position", position).toString();
  }

  /**
   * Finds a position in the answer.
   *
   * @param result the answer with the mandate
   * @param title the title
   * @return the position
   * @throws Exception if the answer is no JSON
   */
  private static JsonNode position(MvcResult result, String title) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    for (JsonNode position : JSON.readTree(body(result)).path("positions")) {
      if (title.equals(position.path("title").asString())) {
        return position;
      }
    }
    throw new AssertionError("no position " + title);
  }

  /**
   * Checks a refusal at {@code templateId}.
   *
   * @param result the answer
   * @param code the expected code
   * @throws Exception if the answer is no JSON
   */
  private static void refused(MvcResult result, String code) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(result)).contains("templateId").contains("\"" + code + "\"");
  }

  /**
   * Exports the only mandate.
   *
   * @param kind the kind of export
   * @return the mandate
   */
  private ExportedMandate exported(ExportKind kind) {
    List<ExportedMandate> mandates = new ArrayList<>();
    export.forEach(ExportScope.all(), kind, mandates::add);
    return mandates.getFirst();
  }
}
