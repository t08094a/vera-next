package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.support.LoginBrowser;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reset codes and invitation codes share their throttling: waiting time per browser and the limit
 * of 100 wrong entries per hour (003 tasks.md T037, FR-012, FR-017, plan T-K4).
 */
class ResetThrottleIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Wrong entries of the instance per hour that start the brake (002 FR-022). */
  private static final int LIMIT = 100;

  /** A well-formed code that does not exist. */
  private static final String WRONG = "AAAA-AAAA-AAAA";

  /** Wrong reset codes make the browser wait also for invitation codes, and the reverse. */
  @Test
  @DisplayName("Fehlversuche mit Rücksetzcodes bremsen die Kontoanlage und umgekehrt")
  void sharesWaitingTime() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    for (int i = 0; i < 3; i++) {
      assertThat(reset(browser).getResponse().getStatus()).isEqualTo(400);
    }

    MvcResult waiting = invitation(browser);

    assertThat(waiting.getResponse().getStatus()).isEqualTo(429);
    assertThat(waiting.getResponse().getHeader("Retry-After")).isEqualTo("30");

    LoginBrowser other = new LoginBrowser(mvc);
    other.state();
    for (int i = 0; i < 3; i++) {
      assertThat(invitation(other).getResponse().getStatus()).isEqualTo(400);
    }
    MvcResult resetWaiting = reset(other);
    assertThat(resetWaiting.getResponse().getStatus()).isEqualTo(429);
    assertThat(resetWaiting.getResponse().getHeader("Retry-After")).isEqualTo("30");
    assertThat(
            JSON.readTree(resetWaiting.getResponse().getContentAsString()).path("code").asString())
        .isEqualTo("TOO_MANY_ATTEMPTS");

    List<Document> rejected = events("RESET_CODE_REJECTED");
    assertThat(rejected).hasSize(3);
    List<Document> throttled = events("RESET_CODE_THROTTLED");
    assertThat(throttled).hasSize(1);
    for (Document event : List.of(rejected.getFirst(), throttled.getFirst())) {
      assertThat(event.getDate("expiresAt").toInstant())
          .isEqualTo(clock.instant().plus(Duration.ofDays(31)));
      assertThat(event.containsKey("userId")).isFalse();
    }
  }

  /** The limit of 100 wrong entries per hour counts both kinds of code together. */
  @Test
  @DisplayName("Obergrenze 100 je Stunde gemeinsam für Rücksetz- und Einladungscodes")
  void sharesInstanceLimit() throws Exception {
    for (int i = 0; i < LIMIT / 2; i++) {
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      assertThat(reset(browser).getResponse().getStatus()).isEqualTo(400);
      LoginBrowser second = new LoginBrowser(mvc);
      second.state();
      assertThat(invitation(second).getResponse().getStatus()).isEqualTo(400);
    }

    LoginBrowser late = new LoginBrowser(mvc);
    late.state();
    MvcResult braked = reset(late);
    MvcResult brakedInvitation = invitation(late);

    assertThat(braked.getResponse().getStatus()).isEqualTo(429);
    assertThat(Long.parseLong(braked.getResponse().getHeader("Retry-After"))).isPositive();
    assertThat(brakedInvitation.getResponse().getStatus()).isEqualTo(429);
  }

  /**
   * Sends a wrong reset code.
   *
   * @param browser the browser
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult reset(LoginBrowser browser) throws Exception {
    return browser.sendJson(
        post("/api/reset/code"),
        JSON.createObjectNode().put("username", "jemand.anders").put("code", WRONG).toString());
  }

  /**
   * Sends a wrong invitation code.
   *
   * @param browser the browser
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult invitation(LoginBrowser browser) throws Exception {
    return browser.sendJson(
        post("/api/registration/invitation"),
        JSON.createObjectNode().put("code", WRONG).toString());
  }

  /**
   * Reads the events of a type.
   *
   * @param type the type
   * @return the events
   */
  private List<Document> events(String type) {
    return mongo.find(
        org.springframework.data.mongodb.core.query.Query.query(
            org.springframework.data.mongodb.core.query.Criteria.where("type").is(type)),
        Document.class,
        "security_events");
  }
}
