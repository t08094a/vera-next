package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * First setup of an instance with a setup code of the operator (002 tasks.md T042; US5; FR-026,
 * FR-027; data-model.md: invitations.kind, invitations.expiresAt, invitation_counter._id).
 */
class FirstAdministratorSetupIT extends RegistrationIntegrationTest {

  @Autowired private SetupCodes setupCodes;

  /** The first person with the setup code becomes administrator without approval (US5-2). */
  @Test
  @DisplayName("mit Einrichtungscode sofort freigeschaltet und Administrator")
  void createsFirstAdministrator() throws Exception {
    String code = setupCodes.create();
    assertThat(storedCode(code).getString("kind")).isEqualTo("SETUP");
    assertThat(storedCode(code).getDate("expiresAt").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofHours(24)));

    String username = complete(new LoginBrowser(mvc), code, 200);

    Document account = account(username);
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.getList("roles", String.class)).containsExactly("ADMINISTRATOR");
    assertThat(storedCode(code).getString("status")).isEqualTo("USED");
    assertThat(events("ROLE_GRANTED")).isEqualTo(1);
  }

  /** A new setup code makes the earlier one invalid (US5-1). */
  @Test
  @DisplayName("neuer Einrichtungscode macht den früheren ungültig")
  void replacesEarlierCode() throws Exception {
    String first = setupCodes.create();
    String second = setupCodes.create();

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    assertThat(redeem(browser, first).getResponse().getStatus()).isEqualTo(400);
    assertThat(storedCode(first).getString("status")).isEqualTo("REVOKED");
    assertThat(redeem(browser, second).getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * With an administrator no setup code is created, and an earlier one is refused neutrally
   * (US5-3).
   */
  @Test
  @DisplayName("mit Administrator kein Einrichtungscode, früherer neutral abgewiesen")
  void refusesSetupWithAdministrator() throws Exception {
    String code = setupCodes.create();
    administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));

    assertThatThrownBy(setupCodes::create).isInstanceOf(IllegalStateException.class);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    assertThat(redeem(browser, code).getResponse().getStatus()).isEqualTo(400);
  }

  /** Two setups at the same time: at most one administrator (Edge Case, FR-027). */
  @Test
  @DisplayName("zwei gleichzeitige Ersteinrichtungen: höchstens ein Administrator")
  void createsAtMostOneFirstAdministrator() throws Exception {
    setupCodes.create();
    String code = setupCodes.create();
    List<LoginBrowser> browsers = new ArrayList<>();
    for (int i = 0; i < 2; i++) {
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      redeem(browser, code);
      password(browser, PASSWORD);
      browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
      browser.createRecoveryCodes();
      browsers.add(browser);
    }
    ExecutorService executor = Executors.newFixedThreadPool(2);
    List<Callable<Integer>> completions = new ArrayList<>();
    for (LoginBrowser browser : browsers) {
      completions.add(() ->
          browser.send(post("/api/auth/recovery-codes/acknowledge")).getResponse().getStatus());
    }
    executor.invokeAll(completions);
    executor.shutdown();

    assertThat(
            mongo
                .getCollection("accounts")
                .countDocuments(new Document("roles", "ADMINISTRATOR").append("status", "ACTIVE")))
        .isEqualTo(1);
  }

  /** Without a valid code there is no account, also on an empty instance (US5-4, SC-001). */
  @Test
  @DisplayName("ohne Code keine Kontoanlage, auch auf leerer Instanz")
  void refusesWithoutCode() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();

    assertThat(redeem(browser, "AAAA-AAAA-AAAA").getResponse().getStatus()).isEqualTo(400);
    assertThat(password(browser, PASSWORD).getResponse().getStatus()).isEqualTo(401);
    assertThat(mongo.getCollection("accounts").countDocuments()).isZero();
  }

  /**
   * Completes an account creation with a code.
   *
   * @param browser the browser
   * @param code the code
   * @param expected expected status of the acknowledgement
   * @return the user name
   * @throws Exception if a request fails
   */
  private String complete(LoginBrowser browser, String code, int expected) throws Exception {
    browser.state();
    String username = json(redeem(browser, code)).path("username").asString();
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(expected);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    return username;
  }
}
