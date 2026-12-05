package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * A login with the old factors while a reset is pending is refused with the reason after both
 * factors (003 tasks.md T039, FR-011, research R8).
 */
class ResetPendingLoginIT extends ResetIntegrationTest {

  /** Password and passkey right: 403 without session, event recorded. */
  @Test
  @DisplayName("Passwort und Passkey → 403 RESET_PENDING ohne Sitzung")
  void passkeyRefusedWithReason() throws Exception {
    Person person = person();
    resetCode(person);
    long succeededBefore = events("LOGIN_SUCCEEDED");

    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
    int status = browser.loginWithPasskey(person.passkey(), true, false);

    assertThat(status).isEqualTo(403);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(
            browser.perform(MockMvcRequestBuilders.get("/api/mandates")).getResponse().getStatus())
        .isEqualTo(401);
    assertThat(events("LOGIN_REFUSED_RESET_PENDING")).isEqualTo(1);
    assertThat(events("LOGIN_SUCCEEDED")).isEqualTo(succeededBefore);
  }

  /**
   * If the refusal cannot be recorded, there is still no session: the refusal holds, only the
   * answer becomes 503 (FR-016, security-review.md).
   */
  @Test
  @DisplayName("Abweisung ohne speicherbares Ereignis: trotzdem keine Sitzung")
  void noSessionWithoutRefusalEvent() throws Exception {
    Person person = person();
    resetCode(person);
    long succeededBefore = events("LOGIN_SUCCEEDED");
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);

    int[] status = new int[1];
    refusingEvents(
        "LOGIN_REFUSED_RESET_PENDING",
        () -> status[0] = browser.loginWithPasskey(person.passkey(), true, false));

    assertThat(status[0]).isEqualTo(503);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(
            browser.perform(MockMvcRequestBuilders.get("/api/mandates")).getResponse().getStatus())
        .isEqualTo(401);
    assertThat(events("LOGIN_SUCCEEDED")).isEqualTo(succeededBefore);
  }

  /** Password and recovery code: 403 with the reason; the code stays used. */
  @Test
  @DisplayName("Passwort und Ersatzcode → 403 RESET_PENDING, Ersatzcode verbraucht")
  void recoveryCodeRefusedAndUsed() throws Exception {
    String username = newAccount();
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                passkey);
    resetCode(new Person(username, account(username).get("_id", UUID.class), null, passkey));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    MvcResult refused = browser.useRecoveryCodeResult(codes.getFirst());

    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(refused)).isEqualTo("RESET_PENDING");
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(events("LOGIN_REFUSED_RESET_PENDING")).isEqualTo(1);
    assertThat(events("RECOVERY_CODE_USED")).isEqualTo(1);
  }

  /** A wrong second factor gives the neutral answer of 001. */
  @Test
  @DisplayName("falscher Faktor neutral")
  void wrongFactorNeutral() throws Exception {
    Person person = person();
    SoftwarePasskey foreign = new SoftwarePasskey(LoginBrowser.ORIGIN);
    activeAccount(foreign);
    resetCode(person);

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD);
    assertThat(browser.loginWithPasskey(foreign, true, true)).isEqualTo(401);
    assertThat(browser.useRecoveryCode("AAAAAAAAAAAAAAAAAAAAAAAAAA")).isEqualTo(401);
    assertThat(new LoginBrowser(mvc).login(person.username(), "falsch und lang genug"))
        .isEqualTo(401);
    assertThat(events("LOGIN_REFUSED_RESET_PENDING")).isZero();
  }
}
