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
import java.time.ZoneId;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Administration of the VAT rates and reading by trusted persons (008 FR-005, FR-012, FR-013; plan
 * T-O8 to T-O10).
 */
class VatRatesIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/vat-rates";

  private static final String TRUSTED = "/api/organisation/vat-rates";

  private Administrator admin;

  /** Every test starts with a logged in administrator and the legal defaults. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** ohne gespeicherte Sätze gelten die gesetzlichen Sätze mit Zeiträumen und Version 0. */
  @Test
  @DisplayName("ohne gespeicherte Sätze gelten die gesetzlichen Sätze mit Zeiträumen, Version 0")
  void legalDefaults() throws Exception {
    JsonNode view = json(admin.browser().send(get(ADMIN)));

    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    JsonNode general = view.path("kinds").get(0);
    assertThat(general.path("preselected").asBoolean()).isTrue();
    assertThat(general.path("periods").get(1).path("rate").asString()).isEqualTo("16");
    assertThat(general.path("periods").get(1).path("validUntil").asString())
        .isEqualTo("2020-12-31");
    assertThat(general.path("periods").get(2).path("rate").asString()).isEqualTo("19");
    assertThat(general.path("periods").get(2).has("validUntil")).isFalse();
    assertThat(view.path("kinds").get(1).path("periods").get(2).path("rate").asString())
        .isEqualTo("7");

    JsonNode today = json(trustedPerson().send(get(TRUSTED))).path("rates");
    assertThat(today).hasSize(2);
    assertThat(today.get(0).path("rate").asString()).isEqualTo("19");
    assertThat(today.get(0).path("validFrom").asString()).isEqualTo("2021-01-01");
    assertThat(today.get(1).path("rate").asString()).isEqualTo("7");
  }

  /** Vertrauenspersonen erhalten nur die heute gültigen Sätze; Vorauswahl rückt nach. */
  @Test
  @DisplayName("Vertrauenspersonen erhalten nur die heute gültigen Sätze; Vorauswahl rückt nach")
  void onlyRatesOfToday() throws Exception {
    admin.reauthenticate();
    LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Europe/Berlin")));
    ObjectNode body = JSON.createObjectNode().put("version", 0);
    ArrayNode kinds = body.putArray("kinds");
    ObjectNode ended = kinds.addObject().put("label", "Beendet").put("preselected", true);
    ended
        .putArray("periods")
        .addObject()
        .put("rate", "16")
        .put("validFrom", "2020-07-01")
        .put("validUntil", today.minusDays(1).toString());
    ObjectNode future = kinds.addObject().put("label", "Künftig").put("preselected", false);
    ArrayNode futurePeriods = future.putArray("periods");
    futurePeriods
        .addObject()
        .put("rate", "7")
        .put("validFrom", "2000-01-01")
        .put("validUntil", today.toString());
    futurePeriods.addObject().put("rate", "9").put("validFrom", today.plusDays(1).toString());
    assertThat(change(body).getResponse().getStatus()).isEqualTo(200);

    JsonNode rates = json(trustedPerson().send(get(TRUSTED))).path("rates");

    assertThat(rates).hasSize(1);
    assertThat(rates.get(0).path("rate").asString()).isEqualTo("7");
    assertThat(rates.get(0).path("preselected").asBoolean()).isTrue();
    assertThat(rates.get(0).path("validUntil").asString()).isEqualTo(today.toString());
  }

  /** Änderung schreibt Dokument, Verlauf und Ereignis; Vertrauensperson liest die neuen Sätze. */
  @Test
  @DisplayName("Änderung schreibt Dokument, Verlauf und Ereignis; Vertrauensperson liest sie")
  void changeAndRead() throws Exception {
    admin.reauthenticate();

    MvcResult changed = change(body(0, "16", "5"));

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    JsonNode view = json(changed);
    assertThat(view.path("version").asLong()).isEqualTo(1);
    assertThat(view.path("lastChangedBy").asString()).isEqualTo(admin.username());
    Document entry = mongo.getCollection("organisation_history").find().first();
    assertThat(entry).isNotNull();
    Document change = entry.getList("changes", Document.class).getFirst();
    assertThat(change.getString("field")).isEqualTo("VAT_RATES");
    assertThat(change.getString("before"))
        .startsWith("Allgemeiner Steuersatz (§ 12 Abs. 1 UStG) (vorausgewählt): 19 % 01.01.2007");
    assertThat(change.getString("after")).startsWith("Satz 16 (vorausgewählt): 16 % ab 01.01.2000");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("VAT_RATES");
    assertThat(event.toJson()).doesNotContain("Satz 16");

    MvcResult second = change(body(1, "19", "7"));
    assertThat(json(second).path("version").asLong()).isEqualTo(2);
    MvcResult unchanged = change(body(2, "19", "7"));
    assertThat(json(unchanged).path("version").asLong()).isEqualTo(2);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(2);

    LoginBrowser trusted = trustedPerson();
    MvcResult read = trusted.send(get(TRUSTED));
    assertThat(read.getResponse().getStatus()).isEqualTo(200);
    assertThat(read.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode rates = json(read).path("rates");
    assertThat(rates.get(0).path("rate").asString()).isEqualTo("19");
    assertThat(json(read).has("version")).isFalse();
  }

  /** ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422; nichts gespeichert. */
  @Test
  @DisplayName("ohne erneute Anmeldung 403; veraltete Version 409; ungültig 422")
  void refusals() throws Exception {
    MvcResult refused = change(body(0, "16", "5"));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change(body(3, "16", "5"));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");

    ObjectNode markup = body(0, "16", "5");
    ((ObjectNode) markup.withArray("kinds").get(0)).put("label", "<b>16</b>");
    MvcResult invalid = change(markup);
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString())
        .contains("kinds[0].label")
        .doesNotContain("<b>");

    ObjectNode overlap = body(0, "16", "5");
    firstPeriods(overlap).addObject().put("rate", "19").put("validFrom", "2010-01-01");
    MvcResult overlapping = change(overlap);
    assertThat(overlapping.getResponse().getStatus()).isEqualTo(422);
    assertThat(overlapping.getResponse().getContentAsString())
        .contains("kinds[0].periods[1].validFrom")
        .contains("OVERLAP");

    MvcResult unknownField = change(body(0, "16", "5").put("owner", "x"));
    assertThat(unknownField.getResponse().getStatus()).isEqualTo(400);

    assertThat(mongo.getCollection("organisation").countDocuments(new Document("_id", "vat_rates")))
        .isZero();
    assertThat(json(admin.browser().send(get(ADMIN))).path("version").asLong()).isZero();
  }

  /** Vertrauensperson darf die Sätze lesen, aber nicht ändern; ohne Anmeldung 401. */
  @Test
  @DisplayName("Vertrauensperson darf die Sätze lesen, aber nicht ändern; ohne Anmeldung 401")
  void onlyAdministratorsChange() throws Exception {
    LoginBrowser trusted = trustedPerson();

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(body(0, "16", "5")))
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
   * Changes the rates as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * The periods of the first kind of a body.
   *
   * @param body the body
   * @return the periods
   */
  private static ArrayNode firstPeriods(ObjectNode body) {
    return (ArrayNode) body.withArray("kinds").get(0).path("periods");
  }

  /**
   * A valid body with two kinds, each with one open period from 2000-01-01, the first preselected.
   *
   * @param version the version
   * @param first the first rate
   * @param second the second rate
   * @return the body
   */
  private static ObjectNode body(long version, String first, String second) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    ArrayNode kinds = body.putArray("kinds");
    kinds
        .addObject()
        .put("label", "Satz " + first)
        .put("note", "Regelfall.")
        .put("preselected", true)
        .putArray("periods")
        .addObject()
        .put("rate", first)
        .put("validFrom", "2000-01-01");
    kinds
        .addObject()
        .put("label", "Satz " + second)
        .put("preselected", false)
        .putArray("periods")
        .addObject()
        .put("rate", second)
        .put("validFrom", "2000-01-01");
    return body;
  }

  /**
   * Reads the answer as JSON.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the answer is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
