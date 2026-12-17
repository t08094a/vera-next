package de.vera.next.reference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.mongodb.client.MongoClient;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reading the reference values by trusted persons and administrators (014 FR-016, FR-019 to 021).
 */
class ReferenceValuesEndpointIT extends IdentityIntegrationTest {

  private static final Instant NOW = Instant.parse("2026-12-03T05:15:00Z");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Every test starts with an empty database and two stored issues and one yield. */
  @BeforeEach
  void values() {
    MongoTestSupport.resetDatabase();
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase(mongo.getDb().getName());
      database
          .getCollection("reference_yields")
          .insertOne(
              new Document("_id", "GRAIN")
                  .append("harvestYear", 2026)
                  .append("yieldPerHectare", "69.9")
                  .append("table", "41241-0001")
                  .append("adoptedAt", Date.from(NOW)));
      for (String month : List.of("2026-03", "2026-04")) {
        database
            .getCollection("reference_price_issues")
            .insertOne(
                new Document("_id", month)
                    .append("issueMonth", month)
                    .append("calendarWeek", 12)
                    .append("editedOn", null)
                    .append(
                        "prices", new Document("WHEAT_BREAD", "19.0").append("FEED_BARLEY", "15.9"))
                    .append("sourceUrl", "https://www.lfl.bayern.de/mam/cms07/iba/dateien/x.pdf")
                    .append("sha256", "a".repeat(64))
                    .append("adoptedAt", Date.from(NOW)));
      }
      database
          .getCollection("reference_status")
          .insertOne(
              new Document("_id", "PRICES")
                  .append("lastAttemptAt", Date.from(NOW))
                  .append("lastOutcome", "REJECTED")
                  .append(
                      "lastRejection",
                      new Document("at", Date.from(NOW))
                          .append("reason", "ROW_MISSING")
                          .append("detail", "RAPESEED")));
    }
  }

  /** Vertrauensperson sieht nur den aktuellen Stand ohne Historie. */
  @Test
  @DisplayName("Vertrauensperson sieht nur den aktuellen Stand ohne Historie")
  void trustedPersonSeesCurrent() throws Exception {
    JsonNode view = json(trustedPerson().send(get("/api/reference-values")));

    assertThat(view.path("yields").get(0).path("culture").asString()).isEqualTo("GRAIN");
    assertThat(view.path("yields").get(0).path("yieldPerHectare").asString()).isEqualTo("69.9");
    assertThat(view.path("prices").path("issueMonth").asString()).isEqualTo("2026-04");
    assertThat(view.path("prices").path("prices").path("WHEAT_BREAD").asString())
        .isEqualTo("19.00");
    assertThat(view.has("priceHistory")).isFalse();
    assertThat(view.toString()).doesNotContain("sourceUrl", "sha256");
  }

  /** Administrator sieht Stand, Ablehnung, Hervorhebung und Verlauf; Schalter aus. */
  @Test
  @DisplayName("Administrator sieht Stand, Ablehnung, Hervorhebung und Verlauf; Schalter aus")
  void administratorSeesState() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));

    JsonNode view = json(admin.browser().send(get("/api/admin/reference-values")));

    assertThat(view.path("priceHistory")).hasSize(2);
    assertThat(view.path("priceHistory").get(0).path("issueMonth").asString()).isEqualTo("2026-04");
    JsonNode yields = view.path("status").get(0);
    assertThat(yields.path("source").asString()).isEqualTo("YIELDS");
    assertThat(yields.path("lastOutcome").asString()).isEqualTo("NOT_CONFIGURED");
    JsonNode prices = view.path("status").get(1);
    assertThat(prices.path("source").asString()).isEqualTo("PRICES");
    assertThat(prices.path("lastOutcome").asString()).isEqualTo("NOT_CONFIGURED");
    assertThat(prices.path("lastRejection").path("reason").asString()).isEqualTo("ROW_MISSING");
    assertThat(prices.path("stale").asBoolean()).isTrue();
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
