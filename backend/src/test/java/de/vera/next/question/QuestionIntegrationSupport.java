package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationSupport;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Helpers of the integration tests of the questions; subclasses choose the database role. */
abstract class QuestionIntegrationSupport extends MandateIntegrationSupport {

  static final JsonMapper JSON = JsonMapper.builder().build();

  static final String OWN = "/api/questions";

  static final String OFFICE = "/api/office/questions";

  static final String COLLECTION = "office_questions";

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
   * A logged in Schreibkraft.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  TrustedPerson clerk() throws Exception {
    return withRoles("OFFICE_CLERK");
  }

  /**
   * Sends a question.
   *
   * @param person who asks
   * @param subject the subject
   * @param text the text
   * @param mandateId the mandate, or {@code null}
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult ask(
      TrustedPerson person,
      @Nullable String subject,
      @Nullable String text,
      @Nullable String mandateId)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("subject", subject);
    body.put("text", text);
    body.put("mandateId", mandateId);
    return postJson(person, OWN, JSON.writeValueAsString(body));
  }

  /**
   * Asks a valid question.
   *
   * @param person who asks
   * @param subject the subject
   * @return the ID of the question
   * @throws Exception if the request fails or is refused
   */
  String asked(TrustedPerson person, String subject) throws Exception {
    return asked(person, subject, null);
  }

  /**
   * Asks a valid question about a mandate.
   *
   * @param person who asks
   * @param subject the subject
   * @param mandateId the mandate, or {@code null}
   * @return the ID of the question
   * @throws Exception if the request fails or is refused
   */
  String asked(TrustedPerson person, String subject, @Nullable String mandateId) throws Exception {
    MvcResult result = ask(person, subject, "Was gilt hier?", mandateId);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(201);
    return JSON.readTree(body(result)).path("question").path("id").asString();
  }

  /**
   * Writes an entry.
   *
   * @param person who writes
   * @param base the endpoint of the side
   * @param id the question
   * @param text the text
   * @param seen how many entries the person saw
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult write(
      TrustedPerson person, String base, String id, @Nullable String text, @Nullable Integer seen)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("text", text);
    body.put("seenEntries", seen);
    return postJson(person, base + "/" + id + "/entries", JSON.writeValueAsString(body));
  }

  /**
   * Closes a question.
   *
   * @param person who closes it
   * @param base the endpoint of the side
   * @param id the question
   * @param seen how many entries the person saw
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult close(TrustedPerson person, String base, String id, int seen) throws Exception {
    return postJson(person, base + "/" + id + "/completion", "{\"seenEntries\":" + seen + "}");
  }

  /**
   * Reads JSON of a successful answer.
   *
   * @param result the result
   * @return the answer
   * @throws Exception if it was refused
   */
  static JsonNode ok(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return JSON.readTree(body(result));
  }

  /**
   * Reads JSON of a path.
   *
   * @param person the logged in person
   * @param path the path
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  JsonNode read(TrustedPerson person, String path) throws Exception {
    return ok(get(person, path));
  }

  /**
   * The subjects of a list in their order.
   *
   * @param page the answer of a list
   * @return the subjects
   */
  static List<String> subjects(JsonNode page) {
    return page.path("items").valueStream().map(row -> row.path("subject").asString()).toList();
  }

  /**
   * The stored question.
   *
   * @param id the question
   * @return the document
   */
  Document stored(String id) {
    Document found = mongo.getCollection(COLLECTION).find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * Checks a refusal.
   *
   * @param result the result
   * @param status the expected status
   * @param code the expected code
   * @throws Exception if the body cannot be read
   */
  static void assertRefused(MvcResult result, int status, String code) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(status);
    assertThat(JSON.readTree(body(result)).path("code").asString()).isEqualTo(code);
  }

  /**
   * Checks a refusal at one field.
   *
   * @param result the result
   * @param field the field
   * @param code the code at the field
   * @throws Exception if the body cannot be read
   */
  static void assertInvalid(MvcResult result, String field, String code) throws Exception {
    assertRefused(result, 422, "VALIDATION_FAILED");
    JsonNode errors = JSON.readTree(body(result)).path("errors");
    assertThat(errors.valueStream().map(error -> error.path("field").asString()))
        .containsExactly(field);
    assertThat(errors.get(0).path("code").asString()).isEqualTo(code);
  }
}
