package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Base of the tests of the catalog through HTTP, with a logged in administrator. */
abstract class CatalogIntegrationTest extends IdentityIntegrationTest {

  /** The administration of the catalog. */
  static final String ADMIN = "/api/admin/position-templates";

  /** The catalog for trusted persons. */
  static final String TRUSTED = "/api/position-templates";

  static final JsonMapper JSON = JsonMapper.builder().build();

  /** The administrator of the test. */
  protected Administrator admin;

  /**
   * Every test starts with a logged in administrator and an empty catalog.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Logs in a trusted person.
   *
   * @return the logged in browser
   * @throws Exception if a request fails
   */
  LoginBrowser trustedPerson() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    return browser;
  }

  /**
   * A valid template of the dead stock.
   *
   * @param title the title
   * @return the body
   */
  static ObjectNode template(String title) {
    return JSON.createObjectNode()
        .put("insuredSum", "deadStock")
        .put("title", title)
        .put("kind", "MACHINE")
        .put("machineType", "SOIL_AND_CROP_CARE");
  }

  /**
   * Sends a body as the administrator; a second passes before, so that the history has an order.
   *
   * @param path the path below the administration of the catalog
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  MvcResult send(String path, ObjectNode body) throws Exception {
    clock.advance(Duration.ofSeconds(1));
    return admin.browser().sendJson(post(ADMIN + path), JSON.writeValueAsString(body));
  }

  /**
   * Creates a template.
   *
   * @param body the body
   * @return the created template
   * @throws Exception if the request fails
   */
  JsonNode created(ObjectNode body) throws Exception {
    MvcResult result = send("", body);
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    return json(result);
  }

  /**
   * Withdraws or restores a template.
   *
   * @param id the ID
   * @param step {@code withdrawal} or {@code restoration}
   * @param version the version
   * @return the result
   * @throws Exception if the request fails
   */
  MvcResult step(String id, String step, long version) throws Exception {
    return send("/" + id + "/" + step, JSON.createObjectNode().put("version", version));
  }

  /**
   * The history for the administrator.
   *
   * @return the entries, newest first
   * @throws Exception if the request fails
   */
  JsonNode history() throws Exception {
    return json(admin.browser().send(get(ADMIN + "/history")));
  }

  /**
   * The titles a list holds.
   *
   * @param templates the templates
   * @return the titles in order
   */
  static List<String> titles(JsonNode templates) {
    List<String> titles = new ArrayList<>();
    templates.forEach(entry -> titles.add(entry.path("title").asString()));
    return titles;
  }

  /**
   * Reads the answer as JSON.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the answer is no JSON
   */
  static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }

  /**
   * Checks status and code of a refusal.
   *
   * @param result the result
   * @param status the expected status
   * @param code the expected code
   * @throws Exception if the answer is no JSON
   */
  static void refused(MvcResult result, int status, String code) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(status);
    assertThat(result.getResponse().getContentAsString()).contains("\"" + code + "\"");
  }
}
