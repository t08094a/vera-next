package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Login of a locked account (003 tasks.md T025, FR-007, research R8, plan T-K5): the password step
 * answers as for an active account; only after a correct second factor the lock is reported,
 * without a session.
 */
class LockedLoginIT extends IdentityIntegrationTest {

  /** Password and passkey: refused with the reason, no session, event recorded (US1-4). */
  @Test
  @DisplayName("Passwort und Passkey → 403 ACCOUNT_LOCKED ohne Sitzung")
  void passkeyRefusedWithReason() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser known = new LoginBrowser(mvc);
    known.login(username, IdentityTestSupport.OWN_PASSWORD);
    known.loginWithPasskey(passkey, true, false);
    known.logout();
    lock(username);
    long succeededBefore = events("LOGIN_SUCCEEDED");
    Object lastLogin = account(username).get("lastLoginAt");

    assertThat(known.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(known.step()).isEqualTo("SECOND_FACTOR");
    int status = known.loginWithPasskey(passkey, true, false);

    assertThat(status).isEqualTo(403);
    assertThat(known.step()).isEqualTo("ANONYMOUS");
    assertThat(known.perform(MockMvcRequestBuilders.get("/api/mandates")).getResponse().getStatus())
        .isEqualTo(401);
    assertThat(events("LOGIN_REFUSED_LOCKED")).isEqualTo(1);
    assertThat(events("LOGIN_SUCCEEDED")).isEqualTo(succeededBefore);
    assertThat(account(username).get("lastLoginAt")).isEqualTo(lastLogin);
  }

  /** Password and recovery code: refused with the reason; the code stays used (FR-007, R8). */
  @Test
  @DisplayName("Passwort und Ersatzcode → 403 ACCOUNT_LOCKED, Ersatzcode verbraucht")
  void recoveryCodeRefusedAndUsed() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));
    lock(username);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    MvcResult refused = browser.useRecoveryCodeResult(codes.getFirst());

    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(refused.getResponse().getContentAsString()).contains("ACCOUNT_LOCKED");
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(events("LOGIN_REFUSED_LOCKED")).isEqualTo(1);
    assertThat(events("RECOVERY_CODE_USED")).isEqualTo(1);
    unlock(username);
    LoginBrowser again = new LoginBrowser(mvc);
    again.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(again.useRecoveryCode(codes.getFirst())).isEqualTo(401);
  }

  /**
   * Wrong factors give the neutral answers of 001, identical to an active account; the password
   * step answers identically too (FR-007, research R8).
   */
  @Test
  @DisplayName("falsche Faktoren neutral, Passwortschritt wie bei aktiven Konten")
  void wrongFactorsNeutral() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String locked = activeAccount(passkey);
    SoftwarePasskey foreign = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String active = activeAccount(foreign);
    lock(locked);

    assertThat(passwordStep(locked, "falsch und lang genug"))
        .isEqualTo(passwordStep(active, "falsch und lang genug"));
    assertThat(passwordStep(locked, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(passwordStep(active, IdentityTestSupport.OWN_PASSWORD));

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(locked, IdentityTestSupport.OWN_PASSWORD);
    assertThat(browser.loginWithPasskey(foreign, true, true)).isEqualTo(401);
    assertThat(browser.useRecoveryCode("AAAAAAAAAAAAAAAAAAAAAAAAAA")).isEqualTo(401);
    assertThat(events("LOGIN_REFUSED_LOCKED")).isZero();
  }

  /**
   * Sends a password step in a new browser and returns status and body without correlation ID.
   *
   * @param username the user name
   * @param password the password
   * @return status and body
   * @throws Exception if the request fails
   */
  private String passwordStep(String username, String password) throws Exception {
    MvcResult result =
        new LoginBrowser(mvc)
            .sendJson(
                MockMvcRequestBuilders.post("/api/auth/login"),
                JSON.createObjectNode()
                    .put("username", username)
                    .put("password", password)
                    .toString());
    return result.getResponse().getStatus()
        + " "
        + result
            .getResponse()
            .getContentAsString()
            .replaceAll("\"correlationId\":\"[^\"]*\"", "")
            .replace(username, "KENNUNG");
  }

  /**
   * Locks an account directly.
   *
   * @param username the user name
   */
  private void lock(String username) {
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(clock.instant()))
                        .append("lockedBy", "OPERATOR")
                        .append("note", "Verdacht"))));
  }

  /**
   * Removes the lock directly.
   *
   * @param username the user name
   */
  private void unlock(String username) {
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username), new Document("$unset", new Document("lock", "")));
  }

  /** JSON mapper for bodies. */
  private static final tools.jackson.databind.json.JsonMapper JSON =
      tools.jackson.databind.json.JsonMapper.builder().build();
}
