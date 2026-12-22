package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.math.BigDecimal;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Administration of the highest share of the clearance costs and reading by trusted persons (013
 * FR-010, FR-011; plan T-P3, T-P4, T-P7).
 */
class SumLimitsIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/sum-limits";

  private static final String TRUSTED = "/api/organisation/sum-limits";

  @Autowired private ClearanceCostLimit limit;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the default. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** ohne Einstellung gilt 15 % mit Version 0, auch für Vertrauenspersonen und das Modul. */
  @Test
  @DisplayName("ohne Einstellung gilt 15 % mit Version 0")
  void defaultShare() throws Exception {
    JsonNode view = json(admin.browser().send(get(ADMIN)));

    assertThat(view.path("clearanceMaxPercent").asString()).isEqualTo("15");
    assertThat(view.path("harvestClearanceMinPercent").asString()).isEqualTo("7.5");
    assertThat(view.path("harvestClearanceMaxPercent").asString()).isEqualTo("30");
    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("clearanceMaxPercent").asString())
        .isEqualTo("15");
    assertThat(limit.clearanceMaxPercent()).isEqualByComparingTo("15");
  }

  /** Änderung schreibt Dokument, Verlauf und Ereignis; unverändert bleibt die Version. */
  @Test
  @DisplayName("Änderung schreibt Dokument, Verlauf und Ereignis; unverändert bleibt die Version")
  void changeAndRead() throws Exception {
    admin.reauthenticate();

    MvcResult changed = change(body(0, "12.0"));

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    JsonNode view = json(changed);
    assertThat(view.path("clearanceMaxPercent").asString()).isEqualTo("12");
    assertThat(view.path("version").asLong()).isEqualTo(1);
    assertThat(view.path("lastChangedBy").asString()).isEqualTo(admin.username());
    Document entry = mongo.getCollection("organisation_history").find().first();
    assertThat(entry).isNotNull();
    Document change = entry.getList("changes", Document.class).getFirst();
    assertThat(change.getString("field")).isEqualTo("CLEARANCE_LIMIT");
    assertThat(change.getString("before")).isEqualTo("15");
    assertThat(change.getString("after")).isEqualTo("12");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("CLEARANCE_LIMIT");
    assertThat(limit.clearanceMaxPercent()).isEqualByComparingTo(new BigDecimal(12));

    assertThat(json(change(body(1, "12.5"))).path("version").asLong()).isEqualTo(2);
    assertThat(json(change(body(2, "12.5"))).path("version").asLong()).isEqualTo(2);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(2);

    MvcResult read = trustedPerson().send(get(TRUSTED));
    assertThat(read.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(read).path("clearanceMaxPercent").asString()).isEqualTo("12.5");
    assertThat(json(read).has("version")).isFalse();
  }

  /** ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422; nichts gespeichert. */
  @Test
  @DisplayName("ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422")
  void refusals() throws Exception {
    MvcResult refused = change(body(0, "12"));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change(body(3, "12"));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");

    MvcResult tooHigh = change(body(0, "51"));
    assertThat(tooHigh.getResponse().getStatus()).isEqualTo(422);
    assertThat(tooHigh.getResponse().getContentAsString())
        .contains("clearanceMaxPercent")
        .contains("OUT_OF_RANGE");
    MvcResult twoDecimals = change(body(0, "12.55"));
    assertThat(twoDecimals.getResponse().getStatus()).isEqualTo(422);
    assertThat(twoDecimals.getResponse().getContentAsString()).contains("INVALID_FORMAT");

    assertThat(change(body(0, "12").put("owner", "x")).getResponse().getStatus()).isEqualTo(400);

    assertThat(
            mongo.getCollection("organisation").countDocuments(new Document("_id", "sum_limits")))
        .isZero();
  }

  /** Spanne der Aufräumarbeiten mit eigenem Verlaufsfeld; Untergrenze ab Obergrenze abgewiesen. */
  @Test
  @DisplayName("Spanne der Aufräumarbeiten: Verlauf HARVEST_CLEARANCE_RANGE, Grenzen geprüft (014)")
  void harvestClearanceRange() throws Exception {
    admin.reauthenticate();

    MvcResult reversed = change(body(0, "15", "30", "30"));
    assertThat(reversed.getResponse().getStatus()).isEqualTo(422);
    assertThat(reversed.getResponse().getContentAsString())
        .contains("harvestClearanceMinPercent")
        .contains("OUT_OF_RANGE");
    assertThat(change(body(0, "15", "7.5", "100.1")).getResponse().getStatus()).isEqualTo(422);

    MvcResult changed = change(body(0, "15", "10.0", "25"));
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    JsonNode view = json(changed);
    assertThat(view.path("harvestClearanceMinPercent").asString()).isEqualTo("10");
    assertThat(view.path("harvestClearanceMaxPercent").asString()).isEqualTo("25");
    assertThat(view.path("clearanceMaxPercent").asString()).isEqualTo("15");
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("HARVEST_CLEARANCE_RANGE");
    assertThat(change.getString("before")).isEqualTo("7,5–30");
    assertThat(change.getString("after")).isEqualTo("10–25");

    JsonNode read = json(trustedPerson().send(get(TRUSTED)));
    assertThat(read.path("harvestClearanceMinPercent").asString()).isEqualTo("10");
    assertThat(read.path("harvestClearanceMaxPercent").asString()).isEqualTo("25");
  }

  /** 020 FR-019: Monate für „gültig ab“ einer Version, 1 bis 36, eigenes Verlaufsfeld. */
  @Test
  @DisplayName("020: „gültig ab“ höchstens … Monate: Vorgabe 12, 1 bis 36, Verlauf")
  void versionValidFromMonths() throws Exception {
    admin.reauthenticate();
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("versionValidFromMonths").asInt())
        .isEqualTo(12);

    MvcResult tooMany = change(body(0, "15").put("versionValidFromMonths", 37));
    assertThat(tooMany.getResponse().getStatus()).isEqualTo(422);
    assertThat(tooMany.getResponse().getContentAsString()).contains("versionValidFromMonths");
    assertThat(change(body(0, "15").put("versionValidFromMonths", 0)).getResponse().getStatus())
        .isEqualTo(422);

    MvcResult changed = change(body(0, "15").put("versionValidFromMonths", 24));
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("versionValidFromMonths").asInt()).isEqualTo(24);
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("VERSION_VALID_FROM_MONTHS");
    assertThat(change.getString("before")).isEqualTo("12");
    assertThat(change.getString("after")).isEqualTo("24");

    // Without the field the stored value stays.
    MvcResult kept = change(body(1, "16"));
    assertThat(json(kept).path("versionValidFromMonths").asInt()).isEqualTo(24);
  }

  /** 021 FR-017: Grenze „Schlepper über …“, Vorgabe 50.000,00, Bereich und Verlauf. */
  @Test
  @DisplayName("021: Grenze für Schlepper: Vorgabe 50000.00, 0,01 bis 10 Mio., Verlauf")
  void tractorValueLimit() throws Exception {
    admin.reauthenticate();
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("tractorValueLimit").asString())
        .isEqualTo("50000.00");

    assertThat(change(body(0, "15").put("tractorValueLimit", "0")).getResponse().getStatus())
        .isEqualTo(422);
    assertThat(
            change(body(0, "15").put("tractorValueLimit", "10000000.01")).getResponse().getStatus())
        .isEqualTo(422);
    MvcResult invalid = change(body(0, "15").put("tractorValueLimit", "60.000"));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString()).contains("INVALID_FORMAT");

    MvcResult changed = change(body(0, "15").put("tractorValueLimit", "60000"));
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("tractorValueLimit").asString()).isEqualTo("60000.00");
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("TRACTOR_VALUE_LIMIT");
    assertThat(change.getString("after")).isEqualTo("60000.00");
  }

  /** Vertrauensperson darf lesen, aber nicht ändern; Administrator nicht über den Lesepfad. */
  @Test
  @DisplayName("Vertrauensperson darf lesen, aber nicht ändern; ohne Anmeldung 401")
  void onlyAdministratorsChange() throws Exception {
    LoginBrowser trusted = trustedPerson();

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(body(0, "12")))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(mvc.perform(get(TRUSTED)).andReturn().getResponse().getStatus()).isEqualTo(401);
    assertThat(admin.browser().send(get(TRUSTED)).getResponse().getStatus()).isEqualTo(403);
  }

  /**
   * Logs in a trusted person.
   *
   * @return the logged in browser
   * @throws Exception if a request fails
   */
  private LoginBrowser trustedPerson() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    return browser;
  }

  /**
   * Changes the share as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * A body.
   *
   * @param version the version
   * @param percent the share
   * @return the body
   */
  private static ObjectNode body(long version, String percent) {
    return body(version, percent, "7.5", "30");
  }

  /**
   * A body with the range of the clearance work (014).
   *
   * @param version the version
   * @param percent the share
   * @param low the lower bound of the range
   * @param high the upper bound of the range
   * @return the body
   */
  private static ObjectNode body(long version, String percent, String low, String high) {
    return JSON.createObjectNode()
        .put("version", version)
        .put("clearanceMaxPercent", percent)
        .put("harvestClearanceMinPercent", low)
        .put("harvestClearanceMaxPercent", high);
  }

  /**
   * Reads the answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the answer is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
