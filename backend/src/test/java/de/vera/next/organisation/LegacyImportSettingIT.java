package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The switch of the import from the old system (024 US4, FR-001; data-model.md:
 * legacy_import.enabled, legacy_import.version).
 */
class LegacyImportSettingIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String PATH = "/api/admin/organisation/legacy-import";

  @Autowired private LegacyImportSetting setting;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the test organisation. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Changes the switch as the administrator.
   *
   * @param enabled the new state
   * @param version the version read before
   * @return the result
   */
  private MvcResult change(boolean enabled, long version) throws Exception {
    return admin
        .browser()
        .sendJson(put(PATH), "{\"enabled\":" + enabled + ",\"version\":" + version + "}");
  }

  /**
   * The JSON of an answer.
   *
   * @param result the result
   * @return the JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }

  /** Off by default, without document; the answer names the key only as configured. */
  @Test
  @DisplayName("Vorgabe aus, Antwort nennt nur keyConfigured")
  void defaultOff() throws Exception {
    MvcResult read = admin.browser().send(get(PATH));

    assertThat(read.getResponse().getStatus()).isEqualTo(200);
    JsonNode body = json(read);
    assertThat(body.path("enabled").asBoolean()).isFalse();
    assertThat(body.path("keyConfigured").asBoolean()).isTrue();
    assertThat(body.path("version").asLong()).isZero();
    assertThat(read.getResponse().getContentAsString()).doesNotContain("Testschluessel01");
    assertThat(setting.enabled()).isFalse();
  }

  /**
   * Switching on needs a renewed login, stands in the history and creates the event {@code
   * ORGANISATION_CHANGED} with kind {@code LEGACY_IMPORT}; an outdated version is refused.
   */
  @Test
  @DisplayName("Einschalten mit erneuter Anmeldung, Verlauf, Ereignis, STALE_VERSION")
  void switchOn() throws Exception {
    MvcResult refused = change(true, 0);
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(setting.enabled()).isFalse();

    admin.reauthenticate();
    MvcResult on = change(true, 0);

    assertThat(on.getResponse().getStatus())
        .as(on.getResponse().getContentAsString())
        .isEqualTo(200);
    assertThat(json(on).path("enabled").asBoolean()).isTrue();
    assertThat(json(on).path("version").asLong()).isEqualTo(1);
    assertThat(json(on).path("lastChangedBy").asString()).isEqualTo(admin.username());
    assertThat(setting.enabled()).isTrue();
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("LEGACY_IMPORT");
    assertThat(change.getString("before")).isEqualTo("aus");
    assertThat(change.getString("after")).isEqualTo("an");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("LEGACY_IMPORT");

    MvcResult stale = change(false, 0);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");
    MvcResult off = change(false, 1);
    assertThat(json(off).path("enabled").asBoolean()).isFalse();
    assertThat(setting.enabled()).isFalse();
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(2);
  }

  /** Invalid input is refused. */
  @Test
  @DisplayName("ungültige Eingabe 422")
  void invalid() throws Exception {
    admin.reauthenticate();

    MvcResult result = admin.browser().sendJson(put(PATH), "{\"version\":0}");

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
  }

  /** Without key the import cannot be switched on (024 FR-001). */
  @Nested
  @TestPropertySource(properties = "vera.legacy-import.key=")
  class WithoutKey {

    /** Switching on is refused with {@code KEY_MISSING}; switching off stays possible. */
    @Test
    @DisplayName("ohne Schlüssel: KEY_MISSING, keyConfigured false")
    void keyMissing() throws Exception {
      admin.reauthenticate();

      MvcResult refused = change(true, 0);

      assertThat(refused.getResponse().getStatus()).isEqualTo(409);
      assertThat(json(refused).path("code").asString()).isEqualTo("KEY_MISSING");
      assertThat(json(admin.browser().send(get(PATH))).path("keyConfigured").asBoolean()).isFalse();
      assertThat(change(false, 0).getResponse().getStatus()).isEqualTo(200);
    }
  }
}
