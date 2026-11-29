package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestPasswordCheck;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Initial setup: own password, passkey, recovery codes (tasks.md T039, FR-005, FR-006, FR-007,
 * FR-054, data-model.md: accounts.status, accounts.setupDeadline, accounts.recoveryCodes).
 */
class InitialSetupIT extends IdentityIntegrationTest {

  /** The setup runs in the order password → passkey → recovery codes (scenario 6). */
  @Test
  @DisplayName("Reihenfolge Passwort → Passkey → Ersatzcodes, dann angemeldet")
  void completesInOrder() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);

    assertThat(browser.login(username, IdentityTestSupport.START_PASSWORD)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("PASSWORD_CHANGE");
    assertThat(account(username).getString("status")).isEqualTo("PENDING_PASSWORD");

    assertThat(
            browser.setInitialPassword(IdentityTestSupport.OWN_PASSWORD).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(browser.step()).isEqualTo("PASSKEY_ENROLLMENT");
    assertThat(account(username).getString("status")).isEqualTo("PENDING_MFA");

    assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(200);
    List<String> codes = browser.createRecoveryCodes();
    assertThat(browser.step()).isEqualTo("PASSKEY_ENROLLMENT");

    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    Document account = account(username);
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.get("setupDeadline")).isNull();
    assertThat(codes).hasSize(10).allMatch(code -> code.matches("[A-Z2-7]{26}"));
    assertThat(Set.copyOf(codes)).hasSize(10);
    assertThat(events("INITIAL_SETUP_COMPLETED")).isEqualTo(1);
  }

  /** Recovery codes are stored only as salted hashes (FR-007). */
  @Test
  @DisplayName("Ersatzcodes nur als Hash mit Salz gespeichert")
  void storesRecoveryCodesHashed() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));

    Document stored = account(username).get("recoveryCodes", Document.class);
    assertThat(stored.get("salt")).isNotNull();
    assertThat(stored.getList("hashes", Object.class)).hasSize(10);
    String json = account(username).toJson();
    assertThat(codes).noneMatch(json::contains);
    assertThat(json).doesNotContain(IdentityTestSupport.OWN_PASSWORD);
  }

  /** The start password is invalid once replaced (FR-005). */
  @Test
  @DisplayName("Startpasswort nach dem Wechsel ungültig")
  void startPasswordInvalidAfterChange() throws Exception {
    String username = newAccount();
    LoginBrowser setup = new LoginBrowser(mvc);
    setup.login(username, IdentityTestSupport.START_PASSWORD);
    setup.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);

    LoginBrowser later = new LoginBrowser(mvc);

    assertThat(later.login(username, IdentityTestSupport.START_PASSWORD)).isEqualTo(401);
    assertThat(later.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(later.step()).isEqualTo("PASSKEY_ENROLLMENT");
  }

  /** The own password follows the rules and must differ from the start password (FR-006). */
  @Test
  @DisplayName("eigenes Passwort nach den Regeln, anders als das Startpasswort")
  void rejectsInvalidOwnPasswords() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.START_PASSWORD);

    assertThat(problemCode(browser.setInitialPassword(IdentityTestSupport.START_PASSWORD)))
        .isEqualTo("SAME_AS_START_PASSWORD");
    assertThat(problemCode(browser.setInitialPassword(TestPasswordCheck.COMPROMISED)))
        .isEqualTo("COMPROMISED");
    assertThat(problemCode(browser.setInitialPassword("Mein Passwort " + username)))
        .isEqualTo("CONTAINS_USERNAME");
    assertThat(browser.step()).isEqualTo("PASSWORD_CHANGE");
  }

  /** Every rejected own password is recorded as rejected input, without the password (FR-037). */
  @Test
  @DisplayName("abgewiesenes eigenes Passwort wird als INPUT_REJECTED protokolliert, ohne Wert")
  void recordsRejectedPasswords() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.START_PASSWORD);
    long before = events("INPUT_REJECTED");

    browser.setInitialPassword("zu kurz");
    browser.setInitialPassword(TestPasswordCheck.COMPROMISED);
    browser.setInitialPassword("Mein Passwort " + username);

    assertThat(events("INPUT_REJECTED") - before).isEqualTo(3);
    Document event =
        mongo.getCollection("security_events").find(new Document("type", "INPUT_REJECTED")).first();
    assertThat(event).isNotNull();
    assertThat(event.get("userId")).isEqualTo(account(username).get("_id"));
    assertThat(event.toJson())
        .doesNotContain("zu kurz")
        .doesNotContain(TestPasswordCheck.COMPROMISED)
        .doesNotContain("Mein Passwort");
  }

  /** Without the compromised-password service no password is set (FR-006). */
  @Test
  @DisplayName("Prüfdienst nicht erreichbar → nichts geändert")
  void rejectsWhenCheckUnavailable() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.START_PASSWORD);
    passwordCheck.setAvailable(false);

    MvcResult result = browser.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);

    assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
    assertThat(account(username).getString("status")).isEqualTo("PENDING_PASSWORD");
  }

  /** Steps cannot be skipped: no passkey before the own password, no codes before a passkey. */
  @Test
  @DisplayName("Schritte lassen sich nicht überspringen")
  void stepsCannotBeSkipped() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.START_PASSWORD);

    assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(403);
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(403);

    browser.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(403);
    assertThat(
            browser
                .send(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/auth/recovery-codes"))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
  }

  /** Before the setup is completed no mandate function is reachable (scenario 7, FR-005). */
  @Test
  @DisplayName("ohne Abschluss kein Mandatszugriff")
  void noMandateAccessBeforeCompletion() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.START_PASSWORD);
    browser.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));

    assertThat(browser.perform(get("/api/mandates")).getResponse().getStatus()).isEqualTo(403);
  }

  /** Without acknowledgement the next login leads back to the setup with new codes. */
  @Test
  @DisplayName("ohne Quittierung führt die nächste Anmeldung zurück zur Einrichtung")
  void unacknowledgedSetupResumes() throws Exception {
    String username = newAccount();
    LoginBrowser first = new LoginBrowser(mvc);
    first.login(username, IdentityTestSupport.START_PASSWORD);
    first.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);
    first.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    List<String> oldCodes = first.createRecoveryCodes();

    LoginBrowser second = new LoginBrowser(mvc);
    second.login(username, IdentityTestSupport.OWN_PASSWORD);

    assertThat(second.step()).isEqualTo("PASSKEY_ENROLLMENT");
    List<String> newCodes = second.createRecoveryCodes();
    assertThat(newCodes).doesNotContainAnyElementsOf(oldCodes);
    assertThat(second.acknowledgeRecoveryCodes()).isEqualTo(200);
  }

  /** After 7 days without completion no login is possible (FR-005). */
  @Test
  @DisplayName("nach 7 Tagen ohne Abschluss keine Anmeldung")
  void deadlineEndsSetup() throws Exception {
    String username = newAccount();
    LoginBrowser started = new LoginBrowser(mvc);
    started.login(username, IdentityTestSupport.START_PASSWORD);
    started.setInitialPassword(IdentityTestSupport.OWN_PASSWORD);

    clock.advance(Duration.ofDays(7).plusSeconds(1));

    assertThat(started.step()).isEqualTo("ANONYMOUS");
    assertThat(new LoginBrowser(mvc).login(username, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);
  }

  /**
   * Reads the problem code of an answer.
   *
   * @param result the answer
   * @return the code
   * @throws Exception if the body cannot be read
   */
  private static String problemCode(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.code");
  }
}
