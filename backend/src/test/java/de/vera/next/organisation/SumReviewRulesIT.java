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

/** Administration of the rule for the review of the insured sums (040 FR-010, plan T-U11). */
class SumReviewRulesIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/review-rules";

  @Autowired private SumReviewRules rules;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the default. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Ohne Einstellung gelten 5 Jahre, danach 1 Jahr, und 20 % ab 01.01.1900 mit Version 0. */
  @Test
  @DisplayName("ohne Einstellung gelten 5 Jahre, danach 1 Jahr, und 20 % mit Version 0")
  void defaults() throws Exception {
    JsonNode view = json(admin.browser().send(get(ADMIN)));

    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    assertThat(view.path("periods")).hasSize(1);
    assertThat(view.path("periods").get(0).path("validFrom").asString()).isEqualTo("1900-01-01");
    assertThat(view.path("periods").get(0).path("years").asInt()).isEqualTo(5);
    assertThat(view.path("periods").get(0).path("yearsAfterReview").asInt()).isEqualTo(1);
    assertThat(view.path("periods").get(0).path("harvestDeviationPercent").asInt()).isEqualTo(20);
    assertThat(rules.on(LocalDate.of(2026, 11, 29))).isEqualTo(new SumReviewRule(5, 1, 20));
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
    assertThat(view.path("periods").get(1).path("years").asInt()).isEqualTo(6);
    assertThat(view.path("periods").get(1).path("yearsAfterReview").asInt()).isEqualTo(2);
    assertThat(view.path("periods").get(1).path("harvestDeviationPercent").asInt()).isEqualTo(30);
    Document change =
        mongo
            .getCollection("organisation_history")
            .find()
            .first()
            .getList("changes", Document.class)
            .getFirst();
    assertThat(change.getString("field")).isEqualTo("REVIEW_RULES");
    assertThat(change.getString("before"))
        .isEqualTo("ab 01.01.1900: 5 Jahre, nach Überprüfung 1 Jahr, 20 %");
    assertThat(change.getString("after"))
        .isEqualTo(
            "ab 01.01.1900: 5 Jahre, nach Überprüfung 1 Jahr, 20 %; "
                + "ab 01.01.2100: 6 Jahre, nach Überprüfung 2 Jahre, 30 %");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("REVIEW_RULES");
    assertThat(event.toJson()).doesNotContain("Jahre");
    assertThat(rules.on(LocalDate.of(2099, 12, 31))).isEqualTo(new SumReviewRule(5, 1, 20));
    assertThat(rules.on(LocalDate.of(2100, 1, 1))).isEqualTo(new SumReviewRule(6, 2, 30));

    assertThat(json(change(body(1, "2100-01-01", 30))).path("version").asLong()).isEqualTo(1);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(1);
    assertThat(json(change(body(1, "2020-01-01", 10))).path("version").asLong()).isEqualTo(2);
    assertThat(rules.on(LocalDate.of(2026, 12, 28))).isEqualTo(new SumReviewRule(6, 2, 10));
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
        .contains("periods[1].harvestDeviationPercent")
        .contains("OUT_OF_RANGE");
    assertThat(change(body(0, "2100-01-01", 30).put("owner", "x")).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(
            mongo.getCollection("organisation").countDocuments(new Document("_id", "review_rules")))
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
   * @param percent the deviation of the second entry
   * @return the body
   */
  private static ObjectNode body(long version, String from, int percent) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    ArrayNode periods = body.putArray("periods");
    periods
        .addObject()
        .put("validFrom", "1900-01-01")
        .put("years", 5)
        .put("yearsAfterReview", 1)
        .put("harvestDeviationPercent", 20);
    periods
        .addObject()
        .put("validFrom", from)
        .put("years", 6)
        .put("yearsAfterReview", 2)
        .put("harvestDeviationPercent", percent);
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
