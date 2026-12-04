package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.invitation.InvitationAttemptLimit;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Waiting times per browser and limit of the instance for the code entry (002 tasks.md T031; US2-3,
 * FR-010, FR-021, FR-022, FR-024; plan T-A1, T-A9).
 */
class InvitationThrottleIT extends RegistrationIntegrationTest {

  @Autowired private InvitationAttemptLimit attemptLimit;

  /** From the third wrong code a browser waits; then even a valid code is refused (US2-3). */
  @Test
  @DisplayName("Wartezeit je Browser ab dem 3. Fehlversuch, auch für gültige Codes")
  void waitsPerBrowser() throws Exception {
    String valid = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    for (int i = 0; i < 3; i++) {
      assertThat(redeem(browser, "AAAA-AAAA-AAAA").getResponse().getStatus()).isEqualTo(400);
    }

    MvcResult waiting = redeem(browser, valid);

    assertThat(waiting.getResponse().getStatus()).isEqualTo(429);
    assertThat(json(waiting).path("code").asString()).isEqualTo("TOO_MANY_ATTEMPTS");
    assertThat(waiting.getResponse().getHeader("Retry-After")).isEqualTo("30");
    assertThat(events("INVITATION_THROTTLED")).isEqualTo(1);
    LoginBrowser other = new LoginBrowser(mvc);
    other.state();
    assertThat(redeem(other, "AAAA-AAAA-AAAA").getResponse().getStatus()).isEqualTo(400);

    clock.advance(Duration.ofSeconds(31));
    assertThat(redeem(browser, valid).getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * A valid code does not reset the counter of the browser before the account creation is complete,
   * so a person with one valid code cannot guess others without waiting (code review of 2026-12-04,
   * finding 5).
   */
  @Test
  @DisplayName("gültiger Code setzt den Zähler nicht zurück")
  void validCodeDoesNotResetCounter() throws Exception {
    String valid = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();

    redeem(browser, "AAAA-AAAA-AAAA");
    assertThat(redeem(browser, valid).getResponse().getStatus()).isEqualTo(200);
    browser.send(
        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
            "/api/registration"));
    redeem(browser, "AAAA-AAAA-AAAA");
    redeem(browser, "AAAA-AAAA-AAAA");

    assertThat(redeem(browser, valid).getResponse().getStatus()).isEqualTo(429);
  }

  /**
   * Completing an account creation without cookie does not reset the shared waiting time of all
   * browsers without cookie (second code review of 2026-12-04, finding 8).
   */
  @Test
  @DisplayName("Abschluss ohne Kennung setzt die gemeinsame Wartezeit nicht zurück")
  void completionWithoutCookieKeepsSharedWait() throws Exception {
    for (int i = 0; i < 3; i++) {
      redeemWithoutCookie();
    }
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    browser.forgetRegistrationCookie();
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(200);

    assertThat(redeemWithoutCookie().getResponse().getStatus()).isEqualTo(429);
  }

  /** Browsers without cookie share one waiting time (FR-010). */
  @Test
  @DisplayName("Browser ohne Kennung teilen sich eine Wartezeit")
  void browsersWithoutCookieShareOneWait() throws Exception {
    for (int i = 0; i < 3; i++) {
      assertThat(redeemWithoutCookie().getResponse().getStatus()).isEqualTo(400);
    }

    assertThat(redeemWithoutCookie().getResponse().getStatus()).isEqualTo(429);
  }

  /**
   * After 100 wrong codes in an hour every entry is refused until the hour ends; refusals during
   * the brake are not recorded one by one; logins are not affected (FR-022).
   */
  @Test
  @DisplayName("Obergrenze 100 je Stunde, Bremse bis Stundenende, Anmeldung unbeeinflusst")
  void limitsInstancePerHour() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String existing = activeAccount(passkey);
    for (int i = 0; i < InvitationAttemptLimitTestValues.LIMIT; i++) {
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      assertThat(redeem(browser, "AAAA-AAAA-AAAA").getResponse().getStatus()).isEqualTo(400);
    }
    long rejected = events("INVITATION_CODE_REJECTED");
    String valid = openCode(InvitationKind.INVITATION);

    LoginBrowser late = new LoginBrowser(mvc);
    late.state();
    MvcResult braked = redeem(late, valid);
    redeem(late, valid);

    assertThat(braked.getResponse().getStatus()).isEqualTo(429);
    assertThat(Long.parseLong(braked.getResponse().getHeader("Retry-After"))).isPositive();
    assertThat(events("INVITATION_CODE_REJECTED")).isEqualTo(rejected);
    assertThat(events("INVITATION_INSTANCE_LIMIT_REACHED")).isEqualTo(1);
    LoginBrowser login = new LoginBrowser(mvc);
    assertThat(login.login(existing, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);

    clock.advance(Duration.ofHours(1));
    assertThat(attemptLimit.summarizeEndedWindows()).isEqualTo(1);
    Document summary =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "INVITATION_INSTANCE_LIMIT_ENDED"))
            .first();
    assertThat(summary).isNotNull();
    assertThat(summary.get("details", Document.class)).containsEntry("count", "2");
    assertThat(attemptLimit.summarizeEndedWindows()).isZero();
    assertThat(redeem(late, valid).getResponse().getStatus()).isEqualTo(200);
  }

  /** From 10,000 refused entries of an hour one event to be reported is written (FR-022). */
  @Test
  @DisplayName("Meldung ab 10.000 abgewiesenen Eingaben je Stunde, einmal")
  void reportsAttackOnce() throws Exception {
    String window =
        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH")
            .format(java.time.ZonedDateTime.ofInstant(clock.instant(), java.time.ZoneOffset.UTC));
    mongo
        .getCollection("invitation_attempts")
        .insertOne(
            new Document("_id", window)
                .append("failures", 100)
                .append("limitReported", true)
                .append("rejectedTotal", 9_999));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();

    redeem(browser, "AAAA-AAAA-AAAA");
    redeem(browser, "AAAA-AAAA-AAAA");

    assertThat(events("INVITATION_ATTACK_REPORTABLE")).isEqualTo(1);
    Document counter = mongo.getCollection("invitation_attempts").find().first();
    assertThat(counter).isNotNull();
    assertThat(counter.getDate("expiresAt").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofHours(24)));
  }

  /**
   * Sends a code entry without any cookie of the code entry, like a bot.
   *
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult redeemWithoutCookie() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    browser.forgetRegistrationCookie();
    return redeem(browser, "AAAA-AAAA-AAAA");
  }

  /** Values of the limit, as in data-model.md: invitation_attempts. */
  private static final class InvitationAttemptLimitTestValues {

    /** Wrong codes per hour before the brake. */
    static final int LIMIT = 100;

    /** Not instantiable. */
    private InvitationAttemptLimitTestValues() {}
  }
}
