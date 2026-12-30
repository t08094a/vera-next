package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Helpers of the tests of proposals and of the evaluation of all positions (048). */
abstract class ProposalIntegrationTest extends MandateIntegrationTest {

  /** Own proposals of a trusted person. */
  static final String OWN = "/api/position-proposals";

  /** Proposals for those who decide. */
  static final String PROPOSALS = "/api/office/position-proposals";

  /** The evaluation. */
  static final String OTHER = "/api/office/other-positions";

  static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * An account with other roles than trusted person, logged in with both factors.
   *
   * @param roles the roles
   * @return the person and its browser
   * @throws Exception if a request fails
   */
  TrustedPerson withRoles(String... roles) throws Exception {
    TrustedPerson person = loggedIn();
    // Roles are read at every request, so the session reflects the change at once.
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", person.id().value()),
            new Document("$set", new Document("roles", List.of(roles))));
    return person;
  }

  /**
   * A logged in Geschäftsführer.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  TrustedPerson manager() throws Exception {
    return withRoles("OFFICE_MANAGER");
  }

  /**
   * A general position of 1,000 € in the dead stock.
   *
   * @param title the title
   * @return the position for a request
   */
  static ObjectNode position(String title) {
    return JSON.createObjectNode()
        .put("kind", "GENERAL")
        .put("insuredSum", "deadStock")
        .put("title", title)
        .put("amount", "1000")
        .put("quantity", "1");
  }

  /**
   * Adds a position; a second passes before, so that proposals have an order.
   *
   * @param person the owner
   * @param mandate the mandate
   * @param position the position
   * @return the result, also a refused one
   * @throws Exception if a request fails
   */
  MvcResult add(TrustedPerson person, String mandate, ObjectNode position) throws Exception {
    clock.advance(Duration.ofSeconds(1));
    return postJson(
        person,
        "/api/mandates/" + mandate + "/positions",
        change(versionOf(person, mandate), position));
  }

  /**
   * Adds a position and returns its ID.
   *
   * @param person the owner
   * @param mandate the mandate
   * @param position the position
   * @return the ID
   * @throws Exception if a request fails or is refused
   */
  String added(TrustedPerson person, String mandate, ObjectNode position) throws Exception {
    return positionId(json(add(person, mandate, position)), position.path("title").asString());
  }

  /**
   * Changes a position.
   *
   * @param person the owner
   * @param mandate the mandate
   * @param id the position
   * @param position the new values
   * @return the result, also a refused one
   * @throws Exception if a request fails
   */
  MvcResult change(TrustedPerson person, String mandate, String id, ObjectNode position)
      throws Exception {
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.put("/api/mandates/" + mandate + "/positions/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(change(versionOf(person, mandate), position)));
  }

  /**
   * Creates a mandate with a proposed position.
   *
   * @param person the trusted person
   * @param title the title
   * @return the ID of the proposal
   * @throws Exception if a request fails or is refused
   */
  String propose(TrustedPerson person, String title) throws Exception {
    added(person, createMandate(person), position(title).put("proposeTemplate", true));
    return json(get(person, OWN)).path("proposals").path(0).path("id").asString();
  }

  /**
   * Finds the ID of a position in a mandate.
   *
   * @param mandate the answer with the mandate
   * @param title the title
   * @return the ID
   */
  static String positionId(JsonNode mandate, String title) {
    for (JsonNode position : mandate.path("positions")) {
      if (title.equals(position.path("title").asString())) {
        return position.path("id").asString();
      }
    }
    throw new AssertionError("no such position");
  }

  /**
   * Sends a body.
   *
   * @param person the person
   * @param path the path
   * @param body the body
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult send(TrustedPerson person, String path, ObjectNode body) throws Exception {
    clock.advance(Duration.ofSeconds(1));
    return postJson(person, path, body.toString());
  }

  /**
   * Stores a template of the dead stock directly.
   *
   * @param id the ID, 22 characters
   * @param title the title
   * @param active whether it is offered
   */
  void storeTemplate(String id, String title, boolean active) {
    Document template =
        new Document("_id", id)
            .append("insuredSum", "deadStock")
            .append("title", title)
            .append("kind", "GENERAL")
            .append("active", active)
            .append("version", 1L)
            .append("updatedAt", Date.from(clock.instant()));
    if (active) {
      template.append("activeKey", "deadStock||" + title.toLowerCase(java.util.Locale.ROOT));
    }
    mongo.insert(template, "position_templates");
  }

  /**
   * Reads JSON of a successful answer.
   *
   * @param result the result
   * @return the answer
   * @throws Exception if it was refused
   */
  static JsonNode json(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return JSON.readTree(body(result));
  }

  /**
   * Checks a refusal.
   *
   * @param result the result
   * @param status the expected status
   * @param parts what the answer names, codes and fields
   * @throws Exception if the answer cannot be read
   */
  static void refused(MvcResult result, int status, String... parts) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(status);
    for (String part : parts) {
      assertThat(body(result)).contains("\"" + part + "\"");
    }
  }

  /**
   * The stored history of the catalog, newest first.
   *
   * @return the entries
   */
  List<Document> history() {
    return mongo
        .getCollection("position_template_history")
        .find()
        .sort(new Document("occurredAt", -1))
        .into(new java.util.ArrayList<>());
  }

  /**
   * The actions of the security events of the catalog, oldest first.
   *
   * @return the actions
   */
  List<String> recordedActions() {
    return mongo
        .getCollection("security_events")
        .find(new Document("type", "POSITION_TEMPLATES_CHANGED"))
        .sort(new Document("occurredAt", 1))
        .map(event -> event.get("details", Document.class).getString("action"))
        .into(new java.util.ArrayList<>());
  }

  /**
   * The body of a change of a position.
   *
   * @param version the version
   * @param position the position
   * @return the JSON
   */
  private static String change(long version, ObjectNode position) {
    return JSON.createObjectNode().put("version", version).set("position", position).toString();
  }
}
