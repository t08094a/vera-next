package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The reset of the own access with a reset code (003 tasks.md T035, US2, FR-012, FR-013,
 * data-model.md: accounts.reset, passkeys.pendingUntil, plan T-K7, T-K8).
 */
class ResetIT extends ResetIntegrationTest {

  @MockitoSpyBean private InvitationCodes codesSpy;

  @MockitoSpyBean private AccountRepository accountsSpy;

  /**
   * The whole reset makes the account active with new factors; roles stay, the code is used, the
   * completion is recorded (US2-2, US2-3, FR-013).
   */
  @Test
  @DisplayName("vollständiger Ablauf → ACTIVE, neue Faktoren, Rollen bleiben, RESET_COMPLETED")
  void completesReset() throws Exception {
    Person person = person();
    List<String> rolesBefore = account(person.username()).getList("roles", String.class);
    String value = resetCode(person);
    SoftwarePasskey newPasskey = new SoftwarePasskey(LoginBrowser.ORIGIN);

    Completed completed = completeReset(person.username(), value, newPasskey);

    assertThat(completed.browser().step()).isEqualTo("AUTHENTICATED");
    assertThat(completed.recoveryCodes()).hasSize(10);
    Document account = account(person.username());
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.getList("roles", String.class)).isEqualTo(rolesBefore);
    assertThat(account.getDate("lastResetAt").toInstant()).isEqualTo(clock.instant());
    assertThat(account.containsKey("reset")).isFalse();
    List<Document> passkeys = passkeys(person.username());
    assertThat(passkeys).hasSize(1);
    assertThat(passkeys.getFirst().containsKey("pendingUntil")).isFalse();
    Document stored = storedCode(value);
    assertThat(stored.getString("status")).isEqualTo("USED");
    Document event = eventsOf("RESET_COMPLETED").getFirst();
    assertThat(event.get("userId")).isEqualTo(person.uuid());
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(stored.get("_id").toString());

    LoginBrowser again = new LoginBrowser(mvc);
    assertThat(again.login(person.username(), NEW_PASSWORD)).isEqualTo(200);
    assertThat(again.loginWithPasskey(newPasskey, true, false)).isEqualTo(200);
    assertThat(again.step()).isEqualTo("AUTHENTICATED");
  }

  /** After the completion the old password, passkey and recovery codes never work again. */
  @Test
  @DisplayName("oldFactorsRefused: altes Passwort, alter Passkey, alte Ersatzcodes nie mehr")
  void oldFactorsRefused() throws Exception {
    SoftwarePasskey oldPasskey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = newAccount();
    List<String> oldCodes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                oldPasskey);
    Person person =
        new Person(username, account(username).get("_id", UUID.class), null, oldPasskey);
    String value = resetCode(person);
    completeReset(username, value, new SoftwarePasskey(LoginBrowser.ORIGIN));

    assertThat(new LoginBrowser(mvc).login(username, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, NEW_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(oldPasskey, true, true)).isNotEqualTo(200);
    assertThat(browser.useRecoveryCode(oldCodes.getFirst())).isNotEqualTo(200);
    assertThat(browser.step()).isNotEqualTo("AUTHENTICATED");
  }

  /**
   * The new password and passkey of a running reset are not valid for a login (data-model.md:
   * accounts.reset.pendingPasswordHash, passkeys.pendingUntil).
   */
  @Test
  @DisplayName("pendingFactorsUnusable: vorläufiges Passwort und Passkey gelten nicht")
  void pendingFactorsUnusable() throws Exception {
    Person person = person();
    String value = resetCode(person);
    SoftwarePasskey newPasskey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    resetUpToRecoveryCodes(new LoginBrowser(mvc), person.username(), value, newPasskey);
    assertThat(passkeys(person.username()))
        .anySatisfy(passkey -> assertThat(passkey.containsKey("pendingUntil")).isTrue());

    assertThat(new LoginBrowser(mvc).login(person.username(), NEW_PASSWORD)).isEqualTo(401);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(newPasskey, true, true)).isNotEqualTo(200);
    assertThat(browser.step()).isNotEqualTo("AUTHENTICATED");
  }

  /**
   * Without a new passkey there are no new recovery codes and no completion; the old factors stay
   * (FR-013, asvs-level2.md: V6 Wiederherstellung umgeht keine stärkeren Faktoren).
   */
  @Test
  @DisplayName("ohne neuen Passkey weder Ersatzcodes noch Abschluss")
  void noCompletionWithoutPasskey() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(redeemReset(browser, person.username(), value).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(resetPassword(browser, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("RESET_PASSKEY");
    Document before = account(person.username());

    MvcResult codes = browser.send(post("/api/auth/recovery-codes"));
    int acknowledged = browser.acknowledgeRecoveryCodes();

    assertThat(codes.getResponse().getStatus()).isEqualTo(403);
    assertThat(acknowledged).isEqualTo(410);
    Document after = account(person.username());
    assertThat(after.getString("status")).isEqualTo("RESET_PENDING");
    assertThat(after.getString("passwordHash")).isEqualTo(before.getString("passwordHash"));
    assertThat(after.get("recoveryCodes")).isEqualTo(before.get("recoveryCodes"));
    assertThat(eventsOf("RESET_COMPLETED")).isEmpty();
    assertThat(browser.step()).isNotEqualTo("AUTHENTICATED");
  }

  /**
   * The old passkeys are not excluded from the registration of the reset, so an authenticator that
   * still holds one can register the new passkey; new passkeys of the reset stay excluded (research
   * R6).
   */
  @Test
  @DisplayName("Registrierung beim Zurücksetzen schließt nur neue Passkeys aus, nicht die alten")
  void doesNotExcludeOldPasskeys() throws Exception {
    Person person = person();
    String oldId = passkeys(person.username()).getFirst().getString("_id");
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    redeemReset(browser, person.username(), value);
    resetPassword(browser, NEW_PASSWORD);

    MvcResult options = browser.send(post("/webauthn/register/options"));

    assertThat(options.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(options).path("excludeCredentials").toString()).doesNotContain(oldId);
    assertThat(browser.registerPasskey(person.passkey())).isEqualTo(200);
    String newId =
        passkeys(person.username()).stream()
            .filter(passkey -> passkey.containsKey("pendingUntil"))
            .findFirst()
            .orElseThrow()
            .getString("_id");
    assertThat(
            json(browser.send(post("/webauthn/register/options")))
                .path("excludeCredentials")
                .toString())
        .contains(newId)
        .doesNotContain(oldId);
  }

  /** Weak passwords are refused by the rules of 001 (001 FR-006, FR-054). */
  @Test
  @DisplayName("Passwort nach den Regeln von 001 → schwaches 422")
  void checksPassword() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    redeemReset(browser, person.username(), value);

    assertThat(resetPassword(browser, "zu kurz").getResponse().getStatus()).isEqualTo(422);
    assertThat(
            resetPassword(browser, person.username() + " und noch mehr Text dazu")
                .getResponse()
                .getStatus())
        .isEqualTo(422);
    assertThat(browser.step()).isEqualTo("RESET_PASSWORD");
  }

  /** The reset ends 60 minutes after redeeming, however active (FR-013). */
  @Test
  @DisplayName("Frist 60 Minuten nach dem Einlösen")
  void endsAfterSixtyMinutes() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    redeemReset(browser, person.username(), value);
    clock.advance(Duration.ofMinutes(14));
    assertThat(resetPassword(browser, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    for (int i = 0; i < 3; i++) {
      clock.advance(Duration.ofMinutes(14));
      assertThat(browser.step()).isEqualTo("RESET_PASSKEY");
    }
    assertThat(account(person.username()).get("reset", Document.class).getDate("expiresAt"))
        .isEqualTo(java.util.Date.from(clock.instant().plus(Duration.ofMinutes(4))));

    clock.advance(Duration.ofMinutes(4));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(account(person.username()).getString("status")).isEqualTo("RESET_PENDING");
  }

  /** Aborting removes provisional data at once; the code stays valid (edge case). */
  @Test
  @DisplayName("Abbruch: vorläufige Angaben weg, Code bleibt gültig")
  void aborts() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    resetUpToRecoveryCodes(
        browser, person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));

    assertThat(browser.send(delete("/api/reset")).getResponse().getStatus()).isEqualTo(204);

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    Document account = account(person.username());
    assertThat(account.getString("status")).isEqualTo("RESET_PENDING");
    assertThat(account.containsKey("reset")).isFalse();
    assertThat(passkeys(person.username())).hasSize(1);
    assertThat(storedCode(value).getString("status")).isEqualTo("OPEN");
    completeReset(person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * A lock, a revocation or a new code during the reset ends it; provisional data is removed
   * (FR-013).
   */
  @Test
  @DisplayName("Sperre, Widerruf oder neuer Code während der Neueinrichtung beenden sie")
  void endsOnChanges() throws Exception {
    Person locked = person();
    LoginBrowser lockedBrowser = running(locked, resetCode(locked));
    MvcResult lock =
        admin
            .browser()
            .sendJson(
                post("/api/admin/accounts/" + locked.id() + "/lock"),
                JSON.createObjectNode().put("note", "Verdacht").toString());
    assertThat(lock.getResponse().getStatus()).isEqualTo(200);
    assertEnded(locked, lockedBrowser);

    Person revoked = person();
    LoginBrowser revokedBrowser = running(revoked, resetCode(revoked));
    assertThat(revokeCode(revoked.id()).getResponse().getStatus()).isEqualTo(200);
    assertEnded(revoked, revokedBrowser);

    Person replaced = person();
    LoginBrowser replacedBrowser = running(replaced, resetCode(replaced));
    assertThat(createCode(replaced.id()).getResponse().getStatus()).isEqualTo(201);
    assertEnded(replaced, replacedBrowser);

    Person early = person();
    LoginBrowser earlyBrowser = new LoginBrowser(mvc);
    redeemReset(earlyBrowser, early.username(), resetCode(early));
    assertThat(createCode(early.id()).getResponse().getStatus()).isEqualTo(201);
    MvcResult expired = resetPassword(earlyBrowser, NEW_PASSWORD);
    assertThat(expired.getResponse().getStatus()).isEqualTo(410);
    assertThat(code(expired)).isEqualTo("RESET_EXPIRED");
    assertThat(account(early.username()).containsKey("reset")).isFalse();
  }

  /**
   * Every invalid combination gives the same answer: wrong user name, code of another account,
   * expired, revoked, used, replaced, locked account (FR-012).
   */
  @Test
  @DisplayName("abgewiesene Kombinationen → alle 400 RESET_REJECTED")
  void rejectsInvalidCombinations() throws Exception {
    Person first = person();
    Person second = person();
    String firstCode = resetCode(first);
    String secondCode = resetCode(second);

    assertRejected("unbekannt.name", firstCode);
    assertRejected(second.username(), firstCode);
    assertRejected(first.username(), "AAAA-BBBB-CCCC");

    String replaced = firstCode;
    firstCode = resetCode(first);
    assertRejected(first.username(), replaced);

    assertThat(revokeCode(second.id()).getResponse().getStatus()).isEqualTo(200);
    assertRejected(second.username(), secondCode);

    completeReset(first.username(), firstCode, new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertRejected(first.username(), firstCode);

    Person locked = person();
    admin
        .browser()
        .sendJson(
            post("/api/admin/accounts/" + locked.id() + "/lock"),
            JSON.createObjectNode().put("note", "Verdacht").toString());
    String lockedCode = resetCode(locked);
    assertRejected(locked.username(), lockedCode);

    Person late = person();
    String lateCode = resetCode(late);
    clock.advance(Duration.ofHours(24));
    assertRejected(late.username(), lateCode);
    assertThat(eventsOf("RESET_CODE_REJECTED")).hasSize(8);
  }

  /** Keyed hash and account lookup run for every entry, also malformed ones (plan T-K8). */
  @Test
  @DisplayName("HMAC und Kontosuche laufen in jedem Fall")
  void alwaysHashesAndLooksUp() throws Exception {
    List<String[]> entries =
        List.of(
            new String[] {"unbekannt.name", "AAAA-BBBB-CCCC"},
            new String[] {"unbekannt.name", "!!!"},
            new String[] {"x".repeat(200), "AAAA-BBBB-CCCC"},
            new String[] {"unbekannt.name", "A".repeat(200)});
    for (String[] entry : entries) {
      clearInvocations(codesSpy, accountsSpy);

      MvcResult result = redeemReset(new LoginBrowser(mvc), entry[0], entry[1]);

      assertThat(result.getResponse().getStatus()).isEqualTo(400);
      assertThat(code(result)).isEqualTo("RESET_REJECTED");
      verify(codesSpy, times(1)).hash(any());
      verify(accountsSpy, times(1)).findByUsername(anyString());
    }
  }

  /**
   * Redeems a code and sets the password and passkey.
   *
   * @param person the account
   * @param value the code
   * @return the browser of the running reset
   * @throws Exception if a request fails
   */
  private LoginBrowser running(Person person, String value) throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    resetUpToRecoveryCodes(
        browser, person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertThat(passkeys(person.username())).hasSize(2);
    return browser;
  }

  /**
   * Checks that a running reset ended with its provisional data.
   *
   * @param person the account
   * @param browser the browser of the reset
   * @throws Exception if a request fails
   */
  private void assertEnded(Person person, LoginBrowser browser) throws Exception {
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(account(person.username()).containsKey("reset")).isFalse();
    assertThat(passkeys(person.username())).hasSize(1);
  }

  /**
   * Checks that an entry is refused with the neutral answer.
   *
   * @param username the user name
   * @param value the code
   * @throws Exception if the request fails
   */
  private void assertRejected(String username, String value) throws Exception {
    MvcResult result = redeemReset(new LoginBrowser(mvc), username, value);
    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(code(result)).isEqualTo("RESET_REJECTED");
  }
}
