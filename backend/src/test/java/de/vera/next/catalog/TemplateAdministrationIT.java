package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Maintenance of the catalog by administrators (037 US2; plan T-V1, T-V5, T-V7, T-V8). */
class TemplateAdministrationIT extends CatalogIntegrationTest {

  private static final String TITLE = "Grubber-Markerwert";

  /** Anlegen wirkt sofort bei Vertrauenspersonen, mit Verlauf und Ereignis ohne Titel. */
  @Test
  @DisplayName("Anlegen wirkt sofort bei Vertrauenspersonen, mit Verlauf und Ereignis ohne Titel")
  void create() throws Exception {
    LoginBrowser trusted = trustedPerson();
    assertThat(json(trusted.send(get(TRUSTED))).path("templates")).isEmpty();

    JsonNode created = created(template("  " + TITLE + " "));

    assertThat(created.path("id").asString()).matches("[A-Za-z0-9_-]{22}");
    assertThat(created.path("title").asString()).isEqualTo(TITLE);
    assertThat(created.path("version").asLong()).isEqualTo(1);
    assertThat(created.path("active").asBoolean()).isTrue();
    assertThat(created.has("group")).isFalse();

    MvcResult read = trusted.send(get(TRUSTED));
    assertThat(read.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode seen = json(read).path("templates").get(0);
    assertThat(seen.path("id").asString()).isEqualTo(created.path("id").asString());
    assertThat(seen.path("machineType").asString()).isEqualTo("SOIL_AND_CROP_CARE");
    assertThat(seen.has("version")).isFalse();

    JsonNode entry = history().get(0);
    assertThat(entry.path("action").asString()).isEqualTo("CREATED");
    assertThat(entry.path("title").asString()).isEqualTo(TITLE);
    assertThat(entry.path("userName").asString()).isEqualTo(admin.username());
    assertThat(entry.path("changes").get(0).path("field").asString()).isEqualTo("insuredSum");
    assertThat(entry.path("changes").get(0).has("before")).isTrue();
    Document stored = mongo.getCollection("position_template_history").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getDate("expiresAt"))
        .isEqualTo(Date.from(clock.instant().plus(Duration.ofDays(731))));

    Document event = lastEvent();
    assertThat(event.get("details", Document.class).getString("action")).isEqualTo("CREATED");
    assertThat(event.toJson()).doesNotContain(TITLE);
  }

  /** Ändern erhöht die Version; ohne Unterschied entsteht nichts; veralteter Stand 409. */
  @Test
  @DisplayName("Ändern erhöht die Version; ohne Unterschied entsteht nichts; veralteter Stand 409")
  void change() throws Exception {
    String id = created(template("Pflug")).path("id").asString();

    JsonNode changed = json(change(id, template("Drehpflug").put("version", 1)));
    assertThat(changed.path("title").asString()).isEqualTo("Drehpflug");
    assertThat(changed.path("version").asLong()).isEqualTo(2);
    JsonNode same = json(change(id, template("Drehpflug").put("version", 2)));
    assertThat(same.path("version").asLong()).isEqualTo(2);

    JsonNode history = history();
    assertThat(history).hasSize(2);
    JsonNode difference = history.get(0).path("changes");
    assertThat(difference).hasSize(1);
    assertThat(difference.get(0).path("field").asString()).isEqualTo("title");
    assertThat(difference.get(0).path("before").asString()).isEqualTo("Pflug");
    assertThat(difference.get(0).path("after").asString()).isEqualTo("Drehpflug");

    refused(change(id, template("Egge").put("version", 1)), 409, "STALE_VERSION");
    refused(change(id, template("Egge")), 422, "version");
    assertThat(change("A".repeat(22), template("Egge").put("version", 1)).getResponse().getStatus())
        .isEqualTo(404);
    assertThat(history()).hasSize(2);
  }

  /** ein entferntes Merkmal verschwindet aus Vorlage und Liste. */
  @Test
  @DisplayName("ein entferntes Merkmal verschwindet aus Vorlage und Liste")
  void changeRemovesProperties() throws Exception {
    String id = created(template("Bohrmaschine")).path("id").asString();
    ObjectNode general =
        JSON.createObjectNode()
            .put("insuredSum", "householdContents")
            .put("group", "KITCHEN")
            .put("title", "Bohrmaschine")
            .put("kind", "GENERAL")
            .put("version", 1);

    JsonNode changed = json(change(id, general));

    assertThat(changed.has("machineType")).isFalse();
    assertThat(changed.path("group").asString()).isEqualTo("KITCHEN");
    assertThat(json(admin.browser().send(get(ADMIN))).path("templates").get(0)).isEqualTo(changed);
  }

  /** Zurückziehen und Wiederaufnehmen; zurückgezogene sind nicht änderbar und bleiben lesbar. */
  @Test
  @DisplayName("Zurückziehen und Wiederaufnehmen; zurückgezogene bleiben lesbar, nicht änderbar")
  void withdrawAndRestore() throws Exception {
    String id = created(template("Videogerät")).path("id").asString();

    JsonNode withdrawn = json(step(id, "withdrawal", 1));
    assertThat(withdrawn.path("active").asBoolean()).isFalse();
    JsonNode seen = json(trustedPerson().send(get(TRUSTED))).path("templates").get(0);
    assertThat(seen.path("active").asBoolean(true)).isFalse();
    refused(change(id, template("Recorder").put("version", 2)), 409, "NOT_ACTIVE");
    refused(step(id, "restoration", 1), 409, "STALE_VERSION");
    assertThat(json(step(id, "withdrawal", 2)).path("version").asLong()).isEqualTo(2);

    // A withdrawn title may be used again; restoring then collides (FR-003).
    String second = created(template("videogerät")).path("id").asString();
    refused(step(id, "restoration", 2), 422, "DUPLICATE");
    step(second, "withdrawal", 1);
    JsonNode restored = json(step(id, "restoration", 2));
    assertThat(restored.path("active").asBoolean()).isTrue();
    assertThat(restored.path("version").asLong()).isEqualTo(3);

    assertThat(history().get(0).path("action").asString()).isEqualTo("RESTORED");
    assertThat(history().get(1).path("action").asString()).isEqualTo("WITHDRAWN");
    refused(step(id, "withdrawal", -1), 422, "version");
    assertThat(step("A".repeat(22), "withdrawal", 1).getResponse().getStatus()).isEqualTo(404);
  }

  /** gleicher Titel in Summe und Gruppe 422, in anderer Gruppe erlaubt; nichts gespeichert. */
  @Test
  @DisplayName("gleicher Titel in Summe und Gruppe 422, in anderer Gruppe erlaubt")
  void duplicates() throws Exception {
    created(template("Pumpe"));
    ObjectNode stable = template("Pumpe").put("group", "CATTLE_STABLE");
    String other = created(stable).path("id").asString();

    refused(send("", template("PUMPE")), 422, "DUPLICATE");
    refused(change(other, template("pumpe").put("version", 1)), 422, "DUPLICATE");

    assertThat(mongo.getCollection("position_templates").countDocuments()).isEqualTo(2);
    assertThat(history()).hasSize(2);
  }

  /** gleichzeitiges Anlegen desselben Titels ergibt genau eine Vorlage. */
  @Test
  @DisplayName("gleichzeitiges Anlegen desselben Titels ergibt genau eine Vorlage")
  void concurrentCreation() throws Exception {
    Callable<Integer> creation = () -> send("", template("Güllefass")).getResponse().getStatus();
    List<Integer> answers = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
      for (Future<Integer> answer : pool.invokeAll(java.util.Collections.nCopies(4, creation))) {
        answers.add(answer.get());
      }
    }

    assertThat(answers).containsExactlyInAnyOrder(201, 422, 422, 422);
    assertThat(mongo.getCollection("position_templates").countDocuments()).isEqualTo(1);
    assertThat(history()).hasSize(1);
  }

  /** dauert ein gleichzeitiges Speichern länger, wartet das Anlegen und gelingt danach. */
  @Test
  @DisplayName("langsames gleichzeitiges Speichern: Anlegen wartet statt mit 500 zu scheitern")
  void waitsForSlowConcurrentSave() throws Exception {
    created(template("Güllefass"));

    MvcResult result =
        SlowConcurrentWriter.during(
            "usage_limits",
            new Document("kind", "TEMPLATE_CHANGE"),
            () -> send("", template("Miststreuer")));

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    assertThat(mongo.getCollection("position_templates").countDocuments()).isEqualTo(2);
    assertThat(history()).hasSize(2);
  }

  /** ungültige Eingaben: Feld und Code ohne Wert, unbekannte Felder 400, nichts gespeichert. */
  @Test
  @DisplayName("ungültige Eingaben: Feld und Code ohne Wert, unbekannte Felder 400")
  void invalid() throws Exception {
    MvcResult invalid = send("", template("Marker\u0007Wert").put("insuredSum", "Falschwert"));

    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString())
        .contains("title", "INVALID_CHARACTERS", "insuredSum", "FORMAT")
        .doesNotContain("Marker", "Falschwert");
    assertThat(send("", template("Egge").put("amount", "5")).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(send("", template("Egge").put("active", false)).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(mongo.getCollection("position_templates").countDocuments()).isZero();
    assertThat(history()).isEmpty();
  }

  /** höchstens 2.000 Vorlagen, zurückgezogene zählen mit. */
  @Test
  @DisplayName("höchstens 2.000 Vorlagen, zurückgezogene zählen mit")
  void limit() throws Exception {
    List<Document> stored = new ArrayList<>();
    for (int i = 0; i < 2000; i++) {
      stored.add(
          new Document("_id", "t-" + i)
              .append("insuredSum", "deadStock")
              .append("title", "Vorlage " + i)
              .append("kind", "GENERAL")
              .append("active", false)
              .append("version", 1L)
              .append("updatedAt", Date.from(clock.instant())));
    }
    mongo.getCollection("position_templates").insertMany(stored);

    refused(send("", template("Eine zu viel")), 422, "TOO_MANY");

    assertThat(json(trustedPerson().send(get(TRUSTED))).path("templates")).hasSize(2000);
  }

  /** nach 500 Änderungen am Tag ist Schluss (FR-019). */
  @Test
  @DisplayName("nach 500 Änderungen am Tag ist Schluss")
  void usageLimit() throws Exception {
    created(template("Erste"));
    mongo
        .getCollection("usage_limits")
        .updateOne(
            new Document("kind", "TEMPLATE_CHANGE"),
            new Document("$set", new Document("count", 500)));

    MvcResult refused = send("", template("Zweite"));

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(mongo.getCollection("position_templates").countDocuments()).isEqualTo(1);
  }

  /** die Liste ist nach Summe, Gruppe und Titel geordnet. */
  @Test
  @DisplayName("die Liste ist nach Summe, Gruppe und Titel geordnet")
  void order() throws Exception {
    created(household("Teppich", "BEDROOM"));
    created(household("Herd", "KITCHEN"));
    created(template("Stall-Lüfter").put("group", "PIG_STABLE"));
    created(template("Zange"));
    created(template("Ähre"));
    created(template("anhänger"));

    assertThat(titles(json(trustedPerson().send(get(TRUSTED))).path("templates")))
        .containsExactly("Ähre", "anhänger", "Zange", "Stall-Lüfter", "Herd", "Teppich");
  }

  /** Vertrauenspersonen lesen nur; die Pflege ist ihnen und ohne Anmeldung verwehrt (SC-005). */
  @Test
  @DisplayName("SC-005: Vertrauenspersonen lesen nur; ohne Anmeldung 401")
  void onlyAdministrators() throws Exception {
    String id = created(template("Egge")).path("id").asString();
    LoginBrowser trusted = trustedPerson();
    String body = JSON.writeValueAsString(template("Walze").put("version", 1));
    String version = "{\"version\":1}";

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(trusted.send(get(ADMIN + "/history")).getResponse().getStatus()).isEqualTo(403);
    assertThat(trusted.sendJson(post(ADMIN), body).getResponse().getStatus()).isEqualTo(403);
    assertThat(trusted.sendJson(put(ADMIN + "/" + id), body).getResponse().getStatus())
        .isEqualTo(403);
    for (String step : List.of("withdrawal", "restoration")) {
      assertThat(
              trusted
                  .sendJson(post(ADMIN + "/" + id + "/" + step), version)
                  .getResponse()
                  .getStatus())
          .isEqualTo(403);
    }
    assertThat(mvc.perform(get(TRUSTED)).andReturn().getResponse().getStatus()).isEqualTo(401);
    assertThat(admin.browser().send(get(TRUSTED)).getResponse().getStatus()).isEqualTo(403);
    assertThat(history()).hasSize(1);
  }

  /**
   * A template of the household contents.
   *
   * @param title the title
   * @param group the room
   * @return the body
   */
  private static ObjectNode household(String title, String group) {
    return JSON.createObjectNode()
        .put("insuredSum", "householdContents")
        .put("group", group)
        .put("title", title)
        .put("kind", "GENERAL");
  }

  /**
   * Changes a template.
   *
   * @param id the ID
   * @param body the body with the version
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(String id, ObjectNode body) throws Exception {
    clock.advance(Duration.ofSeconds(1));
    return admin.browser().sendJson(put(ADMIN + "/" + id), JSON.writeValueAsString(body));
  }

  /**
   * The security event of the catalog.
   *
   * @return the event
   */
  private Document lastEvent() {
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "POSITION_TEMPLATES_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    return event;
  }
}
