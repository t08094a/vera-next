package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationSupport;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Helpers of the integration tests of the office (046); subclasses choose the database role. */
abstract class OfficeIntegrationSupport extends MandateIntegrationSupport {

  static final JsonMapper JSON = JsonMapper.builder().build();

  static final String NOTICES = "/api/office/notices";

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
   * The stored notices, oldest first.
   *
   * @return the documents
   */
  List<Document> stored() {
    return mongo
        .getCollection("office_notices")
        .find()
        .sort(new Document("occurredAt", 1).append("versionNumber", 1))
        .into(new ArrayList<>());
  }

  /**
   * The kinds of the stored notices, oldest first.
   *
   * @return the kinds
   */
  List<String> kinds() {
    return stored().stream().map(notice -> notice.getString("kind")).toList();
  }

  /**
   * The ID of the only stored notice.
   *
   * @return the ID
   */
  String onlyNotice() {
    List<Document> notices = stored();
    assertThat(notices).hasSize(1);
    return notices.getFirst().getString("_id");
  }

  /**
   * Reads JSON of a successful request.
   *
   * @param person the logged in person
   * @param path the path
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  JsonNode json(TrustedPerson person, String path) throws Exception {
    return json(get(person, path));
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
   * Opens a notice.
   *
   * @param person the logged in person
   * @param id the notice
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  JsonNode open(TrustedPerson person, String id) throws Exception {
    return json(person, NOTICES + "/" + id);
  }

  /**
   * Marks a notice as done.
   *
   * @param person the logged in person
   * @param id the notice
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult complete(TrustedPerson person, String id) throws Exception {
    return person.browser().send(MockMvcRequestBuilders.post(NOTICES + "/" + id + "/completion"));
  }

  /**
   * Opens a notice again.
   *
   * @param person the logged in person
   * @param id the notice
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult reopen(TrustedPerson person, String id) throws Exception {
    return person.browser().send(MockMvcRequestBuilders.delete(NOTICES + "/" + id + "/completion"));
  }

  /**
   * Sends a query to a notice.
   *
   * @param person the logged in person
   * @param id the notice
   * @param text the text
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult ask(TrustedPerson person, String id, String text) throws Exception {
    return sendText(person, NOTICES + "/" + id + "/queries", text);
  }

  /**
   * Answers a query of a mandate.
   *
   * @param person the logged in trusted person
   * @param mandateId the mandate
   * @param queryId the query
   * @param text the text
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  MvcResult answer(TrustedPerson person, String mandateId, String queryId, String text)
      throws Exception {
    return sendText(person, "/api/mandates/" + mandateId + "/queries/" + queryId + "/answer", text);
  }

  /**
   * Sends a text.
   *
   * @param person the logged in person
   * @param path the path
   * @param text the text
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult sendText(TrustedPerson person, String path, String text)
      throws Exception {
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(JSON.createObjectNode().put("text", text))));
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
    assertThat((String) JsonPath.read(body(result), "$.code")).isEqualTo(code);
  }

  /**
   * Restricts a mandate as the retention run does (004).
   *
   * @param mandateId the mandate
   */
  void restrict(String mandateId) {
    storeDirectly(
        mandateId,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
  }

  /**
   * Counts security events of a type.
   *
   * @param type the type
   * @return the number
   */
  long events(String type) {
    return count("security_events", new Document("type", type));
  }

  /**
   * Terminates a mandate at the end of the year.
   *
   * @param person the owner
   * @param mandateId the mandate
   * @param receivedOn the receipt
   * @throws Exception if the request fails or is refused
   */
  void terminate(TrustedPerson person, String mandateId, String receivedOn) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + mandateId + "/termination",
            """
            {"version":%d,"confirmed":true,"archivesImmediately":false,"kind":"ORDINARY",
             "receivedOn":"%s"}
            """
                .formatted(versionOf(person, mandateId), receivedOn));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }

  /**
   * The number of a mandate.
   *
   * @param id the mandate
   * @return the number
   */
  int number(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate.getInteger("mandateNumber");
  }
}
