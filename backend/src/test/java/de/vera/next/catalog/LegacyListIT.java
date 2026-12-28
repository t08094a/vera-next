package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** Adoption of the list of the old system (037 US3, FR-016, research R7). */
class LegacyListIT extends CatalogIntegrationTest {

  private static final int LEGACY = 378;

  /** 378 Vorlagen in einem Schritt mit einem Verlaufseintrag; ein zweites Mal keine. */
  @Test
  @DisplayName("378 Vorlagen in einem Schritt mit einem Verlaufseintrag; ein zweites Mal keine")
  void adopt() throws Exception {
    assertThat(list().path("legacyListComplete").asBoolean()).isFalse();

    assertThat(adopted()).isEqualTo(LEGACY);

    JsonNode list = list();
    assertThat(list.path("templates")).hasSize(LEGACY);
    assertThat(list.path("legacyListComplete").asBoolean()).isTrue();
    JsonNode history = history();
    assertThat(history).hasSize(1);
    assertThat(history.get(0).path("action").asString()).isEqualTo("LEGACY_LIST_ADOPTED");
    assertThat(history.get(0).path("count").asInt()).isEqualTo(LEGACY);
    assertThat(history.get(0).has("title")).isFalse();
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "POSITION_TEMPLATES_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class)).containsEntry("count", "378");

    assertThat(adopted()).isZero();
    assertThat(history()).hasSize(1);
  }

  /** geänderte, zurückgezogene und gleichnamige eigene Vorlagen bleiben, wie sie sind. */
  @Test
  @DisplayName("geänderte, zurückgezogene und gleichnamige eigene Vorlagen bleiben, wie sie sind")
  void adoptAgain() throws Exception {
    String own = created(template("ANBAUPFLUG")).path("id").asString();
    // The own template carries the title of an article, so that article is left out.
    assertThat(adopted()).isEqualTo(LEGACY - 1);
    JsonNode first = list().path("templates").get(0);
    step(first.path("id").asString(), "withdrawal", 1);

    assertThat(adopted()).isZero();

    JsonNode list = list();
    assertThat(list.path("legacyListComplete").asBoolean()).isTrue();
    assertThat(list.path("templates")).hasSize(LEGACY);
    assertThat(byId(list, own).path("title").asString()).isEqualTo("ANBAUPFLUG");
    assertThat(byId(list, first.path("id").asString()).path("active").asBoolean()).isFalse();
  }

  /** passt die Liste nicht mehr in den Katalog, entsteht keine einzige Vorlage. */
  @Test
  @DisplayName("passt die Liste nicht mehr in den Katalog, entsteht keine einzige Vorlage")
  void noPartialAdoption() throws Exception {
    List<Document> stored = new ArrayList<>();
    for (int i = 0; i < 1700; i++) {
      stored.add(
          new Document("_id", "t-" + i)
              .append("insuredSum", "livestock")
              .append("title", "Vorlage " + i)
              .append("kind", "GENERAL")
              .append("active", false)
              .append("version", 1L)
              .append("updatedAt", java.util.Date.from(clock.instant())));
    }
    mongo.getCollection("position_templates").insertMany(stored);

    MvcResult result = admin.browser().sendJson(post(ADMIN + "/legacy-list"), "{}");

    refused(result, 422, "TOO_MANY");
    assertThat(mongo.getCollection("position_templates").countDocuments()).isEqualTo(1700);
    assertThat(history()).isEmpty();
  }

  /** Vertrauenspersonen dürfen die Liste nicht übernehmen. */
  @Test
  @DisplayName("Vertrauenspersonen dürfen die Liste nicht übernehmen")
  void onlyAdministrators() throws Exception {
    assertThat(
            trustedPerson().sendJson(post(ADMIN + "/legacy-list"), "{}").getResponse().getStatus())
        .isEqualTo(403);
    assertThat(mongo.getCollection("position_templates").countDocuments()).isZero();
  }

  /**
   * Adopts the list.
   *
   * @return the number of new templates
   * @throws Exception if the request fails
   */
  private int adopted() throws Exception {
    MvcResult result = admin.browser().sendJson(post(ADMIN + "/legacy-list"), "{}");
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    return json(result).path("added").asInt();
  }

  /**
   * The catalog for the administrator.
   *
   * @return the answer
   * @throws Exception if the request fails
   */
  private JsonNode list() throws Exception {
    return json(admin.browser().send(get(ADMIN)));
  }

  /**
   * Finds a template.
   *
   * @param list the answer
   * @param id the ID
   * @return the template
   */
  private static JsonNode byId(JsonNode list, String id) {
    for (JsonNode template : list.path("templates")) {
      if (template.path("id").asString().equals(id)) {
        return template;
      }
    }
    throw new AssertionError("missing " + id);
  }
}
