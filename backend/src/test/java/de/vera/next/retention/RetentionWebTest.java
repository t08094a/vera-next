package de.vera.next.retention;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mongodb.client.MongoClient;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Base of the tests of the retention administration in the web application: an empty database, one
 * logged in administrator, the requests for holds and reads as database administrator (feature
 * 004).
 */
abstract class RetentionWebTest extends IdentityIntegrationTest {

  /** JSON of the requests and answers. */
  protected static final JsonMapper JSON = JsonMapper.builder().build();

  /** Path of the holds. */
  protected static final String HOLDS = "/api/admin/retention/holds";

  /** The logged in administrator. */
  protected Administrator admin;

  /**
   * An empty database and one logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Sets a hold.
   *
   * @param browser the browser of an administrator
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult set(LoginBrowser browser, ObjectNode body) throws Exception {
    return browser.sendJson(post(HOLDS), JSON.writeValueAsString(body));
  }

  /**
   * Requests the lifting of a hold.
   *
   * @param browser the browser of an administrator
   * @param holdId the hold
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult lift(LoginBrowser browser, String holdId) throws Exception {
    return browser.send(post(HOLDS + "/" + holdId + "/lift"));
  }

  /**
   * Revokes a requested lifting.
   *
   * @param browser the browser of an administrator
   * @param holdId the hold
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult revoke(LoginBrowser browser, String holdId) throws Exception {
    return browser.send(delete(HOLDS + "/" + holdId + "/lift"));
  }

  /**
   * Reads the overview of the administrator.
   *
   * @return the overview
   * @throws Exception if the request fails
   */
  protected JsonNode overview() throws Exception {
    return json(admin.browser().send(get("/api/admin/retention")));
  }

  /**
   * A valid body for one mandate number.
   *
   * @param number the number
   * @return the body
   */
  protected static ObjectNode mandateHold(int number) {
    return JSON.createObjectNode()
        .put("scope", "MANDATE")
        .put("mandateNumber", number)
        .put("reasonKind", "TAX_AUDIT")
        .put("note", "Außenprüfung");
  }

  /**
   * A valid body for the instance.
   *
   * @return the body
   */
  protected static ObjectNode instanceHold() {
    return JSON.createObjectNode()
        .put("scope", "INSTANCE")
        .put("reasonKind", "OTHER_LEGAL")
        .put("note", "Aufbewahrungspflicht");
  }

  /**
   * Counts documents as database administrator.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the count
   */
  protected static long count(String collection, Document filter) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      return client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection(collection)
          .countDocuments(filter);
    }
  }

  /**
   * Reads one document as database administrator.
   *
   * @param collection the collection
   * @param id the ID
   * @return the document, or null
   */
  protected static @Nullable Document find(String collection, Object id) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      return client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection(collection)
          .find(new Document("_id", id))
          .first();
    }
  }

  /**
   * Counts refusals of one action and reason (FR-011a).
   *
   * @param action the action
   * @param reason the reason
   * @return the count
   */
  protected static long rejections(String action, String reason) {
    return count(
        "security_events",
        new Document("type", "RETENTION_ACTION_REJECTED")
            .append("details.action", action)
            .append("details.reason", reason));
  }

  /**
   * The value of the guard.
   *
   * @return the sequence number, 0 without guard
   */
  protected static long guard() {
    Document guard = find("retention_state", "guard");
    return guard == null ? 0L : guard.get("seq", Number.class).longValue();
  }

  /**
   * Reads the JSON answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  protected static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
