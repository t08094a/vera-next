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
 * Administration of the most days between handover and closing of version 1 (033 FR-010, plan T-H5)
 * and reading of the days of today by trusted persons.
 */
class HandoverRulesIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/handover-rules";

  private static final String TRUSTED = "/api/organisation/sum-limits";

  @Autowired private HandoverRules rules;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the default. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Ohne Einstellung gelten 20 Tage ab 01.01.1900 mit Version 0. */
  @Test
  @DisplayName("ohne Einstellung gelten 20 Tage mit Version 0")
  void defaults() throws Exception {
    JsonNode view = json(admin.browser().send(get(ADMIN)));

    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    assertThat(view.path("periods")).hasSize(1);
    assertThat(view.path("periods").get(0).path("validFrom").asString()).isEqualTo("1900-01-01");
    assertThat(view.path("periods").get(0).path("days").asInt()).isEqualTo(20);
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("documentsHandoverDays").asInt())
        .isEqualTo(20);
    assertThat(rules.maxDaysBeforeClosing(LocalDate.of(2026, 11, 29))).isEqualTo(20);
  }

  /** Änderung schreibt Dokument, Verlauf und Ereignis; ein künftiger Eintrag gilt noch nicht. */
  @Test
  @DisplayName("Änderung schreibt Dokument, Verlauf und Ereignis; unverändert bleibt die Version")
  void changeAndRead() throws Exception {
    admin.reauthenticate();

    MvcResult changed = change(body(0, "2100-01-01", 30));

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    JsonNode view = json(changed);
    assertThat(view.path("version").asLong()).isEqualTo(1);
    assertThat(view.path("lastChangedBy").asString()).isEqualTo(admin.username());
    assertThat(view.path("periods")).hasSize(2);
    assertThat(view.path("periods").get(1).path("days").asInt()).isEqualTo(30);
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("HANDOVER_RULES");
    assertThat(change.getString("before")).isEqualTo("ab 01.01.1900: 20 Tage");
    assertThat(change.getString("after"))
        .isEqualTo("ab 01.01.1900: 20 Tage; ab 01.01.2100: 30 Tage");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("HANDOVER_RULES");
    assertThat(event.toJson()).doesNotContain("Tage");
    assertThat(rules.maxDaysBeforeClosing(LocalDate.of(2099, 12, 31))).isEqualTo(20);
    assertThat(rules.maxDaysBeforeClosing(LocalDate.of(2100, 1, 1))).isEqualTo(30);

    assertThat(json(change(body(1, "2100-01-01", 30))).path("version").asLong()).isEqualTo(1);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(1);
    assertThat(json(change(body(1, "2020-01-01", 10))).path("version").asLong()).isEqualTo(2);
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("documentsHandoverDays").asInt())
        .isEqualTo(10);
  }

  /** Ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422; nichts gespeichert. */
  @Test
  @DisplayName("ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422")
  void refusals() throws Exception {
    MvcResult refused = change(body(0, "2100-01-01", 30));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change(body(3, "2100-01-01", 30));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");

    MvcResult invalid = change(body(0, "2100-01-01", 0));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString())
        .contains("periods[1].days")
        .contains("OUT_OF_RANGE");
    assertThat(change(body(0, "2100-01-01", 30).put("owner", "x")).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(
            mongo
                .getCollection("organisation")
                .countDocuments(new Document("_id", "handover_rules")))
        .isZero();
  }

  /** Die Pflege ist Administratoren vorbehalten. */
  @Test
  @DisplayName("Vertrauensperson darf die Regel weder lesen noch ändern; ohne Anmeldung 401")
  void onlyAdministratorsChange() throws Exception {
    LoginBrowser trusted = trustedPerson();

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(body(0, "2100-01-01", 30)))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(mvc.perform(get(ADMIN)).andReturn().getResponse().getStatus()).isEqualTo(401);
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
   * A body with the default and another entry.
   *
   * @param version the version
   * @param from the first day of the second entry
   * @param days the days of the second entry
   * @return the body
   */
  private static ObjectNode body(long version, String from, int days) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    ArrayNode periods = body.putArray("periods");
    periods.addObject().put("validFrom", "1900-01-01").put("days", 20);
    periods.addObject().put("validFrom", from).put("days", days);
    return body;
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
