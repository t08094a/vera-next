package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.LocalDate;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Administration of the rules for single items and reading by trusted persons (019 FR-014, FR-015;
 * plan T-A2, T-A7, T-A8).
 */
class SingleItemRulesIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/single-item-rules";

  private static final String TRUSTED = "/api/organisation/single-item-rules";

  @Autowired private SingleItemRules rules;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the default. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Ohne Einstellung gilt die Voreinstellung ab 01.01.1900 mit Version 0. */
  @Test
  @DisplayName("ohne Einstellung gilt 50.000 € / 50 % / 10 % / 50.000 € mit Version 0")
  void defaults() throws Exception {
    JsonNode view = json(admin.browser().send(get(ADMIN)));

    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    JsonNode period = view.path("periods").get(0);
    assertThat(period.path("validFrom").asString()).isEqualTo("1900-01-01");
    assertThat(period.has("validUntil")).isFalse();
    assertThat(period.path("valueLimit").asString()).isEqualTo("50000.00");
    assertThat(period.path("outsideSharePercent").asString()).isEqualTo("50");
    assertThat(period.path("depreciationPercent").asString()).isEqualTo("10");
    assertThat(period.path("floor").asString()).isEqualTo("50000.00");
    JsonNode today = json(trustedPerson().send(get(TRUSTED)));
    assertThat(today.path("valueLimit").asString()).isEqualTo("50000.00");
    assertThat(today.has("periods")).isFalse();
  }

  /**
   * Änderung schreibt Dokument, Verlauf und Ereignis ohne Werte; unverändert bleibt die Version.
   */
  @Test
  @DisplayName("Änderung schreibt Dokument, Verlauf und Ereignis; unverändert bleibt die Version")
  void changeAndRead() throws Exception {
    admin.reauthenticate();

    MvcResult changed = change(body(0, "2099-12-31", "5"));

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    JsonNode view = json(changed);
    assertThat(view.path("version").asLong()).isEqualTo(1);
    assertThat(view.path("lastChangedBy").asString()).isEqualTo(admin.username());
    assertThat(view.path("periods")).hasSize(2);
    assertThat(view.path("periods").get(1).path("depreciationPercent").asString()).isEqualTo("5");
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("SINGLE_ITEM_RULES");
    assertThat(change.getString("before")).contains("ab 01.01.1900").contains("Satz 10 %");
    assertThat(change.getString("after")).contains("ab 01.01.2100").contains("Satz 5 %");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind"))
        .isEqualTo("SINGLE_ITEM_RULES");
    assertThat(event.toJson()).doesNotContain("50000").doesNotContain("Satz");
    assertThat(rules.validOn(LocalDate.of(2100, 1, 1)).orElseThrow().depreciationPercent())
        .isEqualByComparingTo("5");
    assertThat(rules.today().depreciationPercent()).isEqualByComparingTo("10");

    assertThat(json(change(body(1, "2099-12-31", "5"))).path("version").asLong()).isEqualTo(1);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(1);
  }

  /** Ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422; nichts gespeichert. */
  @Test
  @DisplayName("ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422")
  void refusals() throws Exception {
    MvcResult refused = change(body(0, "2099-12-31", "5"));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change(body(3, "2099-12-31", "5"));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");

    MvcResult invalid = change(body(0, "2099-12-31", "0"));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString())
        .contains("periods[1].depreciationPercent")
        .contains("OUT_OF_RANGE");
    MvcResult gap = change(body(0, "2099-06-30", "5"));
    assertThat(gap.getResponse().getContentAsString()).contains("GAP");

    assertThat(change(body(0, "2099-12-31", "5").put("owner", "x")).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(
            mongo
                .getCollection("organisation")
                .countDocuments(new Document("_id", "single_item_rules")))
        .isZero();
  }

  /** Vertrauensperson darf lesen, aber nicht ändern; Administrator nicht über den Lesepfad. */
  @Test
  @DisplayName("Vertrauensperson darf lesen, aber nicht ändern; ohne Anmeldung 401")
  void onlyAdministratorsChange() throws Exception {
    LoginBrowser trusted = trustedPerson();

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(body(0, "2099-12-31", "5")))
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
   * Changes the rules as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * A body with the default until a day and another rate from the next day.
   *
   * @param version the version
   * @param until the last day of the default
   * @param rate the rate of the second period
   * @return the body
   */
  private static ObjectNode body(long version, String until, String rate) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    ArrayNode periods = body.putArray("periods");
    periods.add(period("1900-01-01", until, "10"));
    periods.add(period("2100-01-01", null, rate));
    return body;
  }

  /**
   * A period.
   *
   * @param from the first day
   * @param until the last day, or null
   * @param rate the rate
   * @return the period
   */
  private static ObjectNode period(String from, @Nullable String until, String rate) {
    ObjectNode period =
        JSON.createObjectNode()
            .put("validFrom", from)
            .put("valueLimit", "50000")
            .put("outsideSharePercent", "50")
            .put("depreciationPercent", rate)
            .put("floor", "50000");
    return until == null ? period : period.put("validUntil", until);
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
