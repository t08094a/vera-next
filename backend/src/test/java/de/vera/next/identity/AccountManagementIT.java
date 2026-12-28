package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestPasswordCheck;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests of the management of the own access (tasks.md T093; US6; FR-003, FR-037,
 * FR-039, FR-049 to FR-052, FR-062).
 */
class AccountManagementIT extends IdentityIntegrationTest {

  /** A new valid own password. */
  private static final String NEW_PASSWORD = "ein ganz neues langes Passwort für später";

  @MockitoSpyBean private SecurityEventLog eventLog;

  @MockitoSpyBean private de.vera.next.identity.internal.PasswordHashing hashing;

  /**
   * A logged in person: account with completed setup, logged in with both factors in a new browser
   * on a new device.
   *
   * @param passkey the passkey of the account
   * @return the user name and the browser
   * @throws Exception if a request fails
   */
  private Person loggedIn(SoftwarePasskey passkey) throws Exception {
    String username = activeAccount(passkey);
    return new Person(username, logIn(username, IdentityTestSupport.OWN_PASSWORD, passkey));
  }

  /**
   * Logs in with password and passkey in a new browser.
   *
   * @param username the user name
   * @param password the password
   * @param passkey the passkey
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser logIn(String username, String password, SoftwarePasskey passkey)
      throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, password)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    return browser;
  }

  /**
   * Password step of a renewed login.
   *
   * @param browser the browser
   * @param password the password
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  private static int reauthenticate(LoginBrowser browser, String password) throws Exception {
    return json(
            browser, post("/api/account/reauthentication"), "{\"password\":\"" + password + "\"}")
        .getResponse()
        .getStatus();
  }

  /**
   * Renewed login with password and passkey.
   *
   * @param browser the browser
   * @param passkey the passkey
   * @throws Exception if a request fails
   */
  private static void reauthenticateFully(LoginBrowser browser, SoftwarePasskey passkey)
      throws Exception {
    assertThat(reauthenticate(browser, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
  }

  /**
   * Sends a JSON body.
   *
   * @param browser the browser
   * @param request the request
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult json(
      LoginBrowser browser,
      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
      String body)
      throws Exception {
    return browser.send(request.contentType(MediaType.APPLICATION_JSON).content(body));
  }

  /**
   * Sends {@code changePassword}.
   *
   * @param browser the browser
   * @param current the current password
   * @param next the new password
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult changePassword(LoginBrowser browser, String current, String next)
      throws Exception {
    return json(
        browser,
        put("/api/account/password"),
        "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}");
  }

  /**
   * The body of an answer.
   *
   * @param result the result
   * @return the body
   * @throws Exception if it cannot be read
   */
  private static String body(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }

  /** FR-051, scenario 2: without renewed login nothing is changed. */
  @Test
  @DisplayName("ohne erneute Anmeldung keine Änderung an Passwort, Passkeys und Ersatzcodes")
  void changesNeedRenewedLogin() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    LoginBrowser browser = person.browser();
    String credentialId =
        JsonPath.read(body(browser.send(get("/api/account/passkeys"))), "$[0].credentialId");

    List<Integer> statuses =
        List.of(
            changePassword(browser, IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD)
                .getResponse()
                .getStatus(),
            browser.send(post("/api/account/recovery-codes")).getResponse().getStatus(),
            browser.send(post("/webauthn/register/options")).getResponse().getStatus(),
            browser.send(delete("/webauthn/register/" + credentialId)).getResponse().getStatus());

    assertThat(statuses).containsOnly(403);
    assertThat(reauthenticate(browser, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(
            changePassword(browser, IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD)
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
  }

  /** FR-051: the renewed login with both factors counts for 5 minutes. */
  @Test
  @DisplayName("erneute Anmeldung mit beiden Faktoren gilt 5 Minuten")
  void renewedLoginLastsFiveMinutes() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);

    reauthenticateFully(person.browser(), passkey);

    String until = person.browser().state().path("reauthenticatedUntil").asString();
    assertThat(until).isEqualTo(clock.instant().plus(Duration.ofMinutes(5)).toString());
    assertThat(events("REAUTHENTICATED")).isEqualTo(1);
    assertThat(person.browser().send(post("/api/account/recovery-codes")).getResponse().getStatus())
        .isEqualTo(200);
    clock.advance(Duration.ofMinutes(5));
    assertThat(person.browser().send(post("/api/account/recovery-codes")).getResponse().getStatus())
        .isEqualTo(403);
  }

  /** FR-003: wrong passwords of a renewed login count; the session stays. */
  @Test
  @DisplayName("Fehlversuche der erneuten Anmeldung führen zur Wartezeit, die Sitzung bleibt")
  void renewedLoginIsThrottled() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);

    for (int i = 0; i < 3; i++) {
      assertThat(reauthenticate(person.browser(), "falsches Passwort lang genug")).isEqualTo(401);
    }

    assertThat(reauthenticate(person.browser(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(401);
    assertThat(events("LOGIN_THROTTLED")).isEqualTo(1);
    assertThat(person.browser().step()).isEqualTo("AUTHENTICATED");
  }

  /** Scenario 1, FR-049, FR-062: only the new password counts; other devices are forgotten. */
  @Test
  @DisplayName("Passwortwechsel: nur das neue gilt, andere bekannte Geräte werden vergessen")
  void changesPassword() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    logIn(person.username(), IdentityTestSupport.OWN_PASSWORD, passkey);
    Object userId = account(person.username()).get("_id");
    assertThat(mongo.getCollection("known_devices").countDocuments(new Document("userId", userId)))
        .isEqualTo(3);
    reauthenticateFully(person.browser(), passkey);

    MvcResult wrongCurrent = changePassword(person.browser(), "nicht das aktuelle", NEW_PASSWORD);
    MvcResult compromised =
        changePassword(
            person.browser(), IdentityTestSupport.OWN_PASSWORD, TestPasswordCheck.COMPROMISED);
    MvcResult same =
        changePassword(
            person.browser(), IdentityTestSupport.OWN_PASSWORD, IdentityTestSupport.OWN_PASSWORD);
    MvcResult changed =
        changePassword(person.browser(), IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD);

    assertThat((String) JsonPath.read(body(wrongCurrent), "$.errors[0].code"))
        .isEqualTo("WRONG_PASSWORD");
    assertThat((String) JsonPath.read(body(compromised), "$.errors[0].code"))
        .isEqualTo("COMPROMISED");
    assertThat((String) JsonPath.read(body(same), "$.errors[0].code"))
        .isEqualTo("SAME_AS_CURRENT_PASSWORD");
    assertThat(changed.getResponse().getStatus()).isEqualTo(204);
    assertThat(events("PASSWORD_CHANGED")).isEqualTo(2);
    assertThat(new LoginBrowser(mvc).login(person.username(), IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);
    assertThat(new LoginBrowser(mvc).login(person.username(), NEW_PASSWORD)).isEqualTo(200);
    assertThat(mongo.getCollection("known_devices").countDocuments(new Document("userId", userId)))
        .isEqualTo(1);
    assertThat(person.browser().step()).isEqualTo("AUTHENTICATED");
  }

  /** Scenario 3, FR-050: passkeys are added, named and removed; the last one stays. */
  @Test
  @DisplayName("Passkey hinzufügen, benennen, entfernen; der letzte bleibt")
  void managesPasskeys() throws Exception {
    SoftwarePasskey first = new SoftwarePasskey(LoginBrowser.ORIGIN);
    SoftwarePasskey second = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(first);
    LoginBrowser browser = person.browser();
    reauthenticateFully(browser, first);

    assertThat(browser.registerPasskey(second)).isEqualTo(200);
    String passkeys = body(browser.send(get("/api/account/passkeys")));
    List<String> ids = JsonPath.read(passkeys, "$[*].credentialId");
    List<String> labels = JsonPath.read(passkeys, "$[*].label");
    assertThat(ids).hasSize(2);
    assertThat(labels).containsOnly("Testgerät");
    assertThat(events("PASSKEY_ADDED")).isEqualTo(2);

    MvcResult removed = browser.send(delete("/webauthn/register/" + ids.get(0)));
    MvcResult last = browser.send(delete("/webauthn/register/" + ids.get(1)));
    MvcResult unknown = browser.send(delete("/webauthn/register/AAAAAAAAAAAAAAAAAAAAAA"));

    assertThat(removed.getResponse().getStatus()).isEqualTo(204);
    assertThat(last.getResponse().getStatus()).isEqualTo(409);
    assertThat((String) JsonPath.read(body(last), "$.code")).isEqualTo("LAST_PASSKEY");
    assertThat(unknown.getResponse().getStatus()).isEqualTo(404);
    assertThat(events("PASSKEY_REMOVED")).isEqualTo(1);
    List<String> remaining =
        JsonPath.read(body(browser.send(get("/api/account/passkeys"))), "$[*].credentialId");
    assertThat(remaining).containsExactly(ids.get(1));
  }

  /** A password change that meets a concurrent change of the account waits for it (no 500). */
  @Test
  @DisplayName("gleichzeitige Änderung am Konto: Passwortwechsel wartet statt mit 500 zu scheitern")
  void passwordChangeWaitsForConcurrentChange() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    reauthenticateFully(person.browser(), passkey);
    long changedBefore = events("PASSWORD_CHANGED");

    MvcResult changed =
        SlowConcurrentWriter.during(
            "accounts",
            new Document("username", person.username()),
            () -> changePassword(person.browser(), IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD));

    assertThat(changed.getResponse().getStatus()).isEqualTo(204);
    assertThat(events("PASSWORD_CHANGED") - changedBefore).isEqualTo(1);
  }

  /**
   * A wrong current password counts as a failed attempt and waits like the login (FR-003; code
   * review of 2026-12-01).
   */
  @Test
  @DisplayName("falsches aktuelles Passwort beim Wechsel zählt als Fehlversuch mit Wartezeit")
  void wrongCurrentPasswordIsThrottled() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    reauthenticateFully(person.browser(), passkey);
    long failedBefore = events("LOGIN_FAILED");

    for (int i = 0; i < 3; i++) {
      changePassword(person.browser(), "nicht das aktuelle", NEW_PASSWORD);
    }
    MvcResult blocked =
        changePassword(person.browser(), IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD);

    assertThat(events("LOGIN_FAILED") - failedBefore).isEqualTo(3);
    assertThat(blocked.getResponse().getStatus()).isNotEqualTo(204);
    assertThat(events("PASSWORD_CHANGED")).isEqualTo(1);
  }

  /** The removal of a passkey needs the CSRF token like every other change (ASVS 3.5.1). */
  @Test
  @DisplayName("Passkey entfernen ohne CSRF-Token wird abgewiesen")
  void removalNeedsCsrfToken() throws Exception {
    SoftwarePasskey first = new SoftwarePasskey(LoginBrowser.ORIGIN);
    SoftwarePasskey second = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(first);
    LoginBrowser browser = person.browser();
    reauthenticateFully(browser, first);
    assertThat(browser.registerPasskey(second)).isEqualTo(200);
    List<String> ids =
        JsonPath.read(body(browser.send(get("/api/account/passkeys"))), "$[*].credentialId");

    MvcResult forged = browser.perform(delete("/webauthn/register/" + ids.get(0)));

    assertThat(forged.getResponse().getStatus()).isEqualTo(403);
    assertThat(events("PASSKEY_REMOVED")).isZero();
    List<String> remaining =
        JsonPath.read(body(browser.send(get("/api/account/passkeys"))), "$[*].credentialId");
    assertThat(remaining).hasSize(2);
  }

  /** A foreign passkey cannot be removed; the answer equals an unknown one. */
  @Test
  @DisplayName("fremder Passkey nicht entfernbar, Antwort wie unbekannt")
  void foreignPasskey() throws Exception {
    SoftwarePasskey own = new SoftwarePasskey(LoginBrowser.ORIGIN);
    SoftwarePasskey othersFirst = new SoftwarePasskey(LoginBrowser.ORIGIN);
    SoftwarePasskey othersSecond = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(own);
    Person other = loggedIn(othersFirst);
    reauthenticateFully(other.browser(), othersFirst);
    assertThat(other.browser().registerPasskey(othersSecond)).isEqualTo(200);
    String foreign =
        JsonPath.read(
            body(other.browser().send(get("/api/account/passkeys"))), "$[0].credentialId");
    reauthenticateFully(person.browser(), own);

    MvcResult result = person.browser().send(delete("/webauthn/register/" + foreign));

    assertThat(result.getResponse().getStatus()).isEqualTo(404);
    List<String> stillThere =
        JsonPath.read(
            body(other.browser().send(get("/api/account/passkeys"))), "$[*].credentialId");
    assertThat(stillThere).hasSize(2);
  }

  /** Scenario 4: new recovery codes are shown once and make all earlier ones invalid. */
  @Test
  @DisplayName("neue Ersatzcodes machen alle früheren ungültig")
  void regeneratesRecoveryCodes() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = newAccount();
    List<String> oldCodes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                passkey);
    LoginBrowser browser = logIn(username, IdentityTestSupport.OWN_PASSWORD, passkey);
    reauthenticateFully(browser, passkey);

    MvcResult result = browser.send(post("/api/account/recovery-codes"));

    List<String> newCodes = JsonPath.read(body(result), "$.recoveryCodes");
    assertThat(newCodes).hasSize(10).doesNotContainAnyElementsOf(oldCodes);
    assertThat(events("RECOVERY_CODES_REGENERATED")).isEqualTo(1);
    LoginBrowser withOld = new LoginBrowser(mvc);
    withOld.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(withOld.useRecoveryCode(oldCodes.get(0))).isEqualTo(401);
    LoginBrowser withNew = new LoginBrowser(mvc);
    withNew.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(withNew.useRecoveryCode(newCodes.get(0))).isEqualTo(200);
  }

  /** A recovery code also completes a renewed login. */
  @Test
  @DisplayName("Ersatzcode als zweiter Faktor der erneuten Anmeldung")
  void recoveryCodeForRenewedLogin() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                passkey);
    LoginBrowser browser = logIn(username, IdentityTestSupport.OWN_PASSWORD, passkey);
    assertThat(browser.useRecoveryCode(codes.get(0))).isEqualTo(403);

    assertThat(reauthenticate(browser, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.useRecoveryCode(codes.get(0))).isEqualTo(200);

    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    assertThat(browser.send(post("/api/account/recovery-codes")).getResponse().getStatus())
        .isEqualTo(200);
  }

  /** Scenario 5, FR-039, FR-052, FR-062: sessions are listed and ended after one factor. */
  @Test
  @DisplayName("Sitzungsübersicht; andere Sitzung nach Bestätigung mit einem Faktor beenden")
  void endsOtherSession() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    LoginBrowser other = logIn(person.username(), IdentityTestSupport.OWN_PASSWORD, passkey);
    Object userId = account(person.username()).get("_id");
    long devicesBefore =
        mongo.getCollection("known_devices").countDocuments(new Document("userId", userId));

    String sessions = body(person.browser().send(get("/api/account/sessions")));
    List<Boolean> current = JsonPath.read(sessions, "$[*].current");
    assertThat(current).containsOnlyOnce(true).hasSize(3);
    assertThat(sessions).doesNotContain(other.sessionCookie().getValue());
    String ref = reference(other.sessionCookie().getValue());
    List<String> refs = JsonPath.read(sessions, "$[*].sessionRef");
    assertThat(refs).contains(ref);
    assertThat(
            person.browser().send(delete("/api/account/sessions/" + ref)).getResponse().getStatus())
        .isEqualTo(403);

    assertThat(reauthenticate(person.browser(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    MvcResult ended = person.browser().send(delete("/api/account/sessions/" + ref));

    assertThat(ended.getResponse().getStatus()).isEqualTo(204);
    assertThat(other.listMandates()).isEqualTo(401);
    assertThat(person.browser().step()).isEqualTo("AUTHENTICATED");
    assertThat(events("SESSION_REVOKED")).isEqualTo(1);
    assertThat(mongo.getCollection("known_devices").countDocuments(new Document("userId", userId)))
        .isEqualTo(devicesBefore - 1);
    assertThat(
            person.browser().send(delete("/api/account/sessions/" + ref)).getResponse().getStatus())
        .isEqualTo(404);
  }

  /** FR-052: all other sessions are ended at once; ending succeeds without its event (FR-037). */
  @Test
  @DisplayName("alle anderen Sitzungen beenden, auch wenn das Ereignis nicht gespeichert wird")
  void endsAllOtherSessions() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    LoginBrowser second = logIn(person.username(), IdentityTestSupport.OWN_PASSWORD, passkey);
    LoginBrowser third = logIn(person.username(), IdentityTestSupport.OWN_PASSWORD, passkey);
    assertThat(reauthenticate(person.browser(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.SESSIONS_TERMINATED, new IllegalStateException()))
        .when(eventLog)
        .record(argThat(event -> event.type() == SecurityEventType.SESSIONS_TERMINATED));

    MvcResult result = person.browser().send(post("/api/account/sessions/terminate-others"));

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
    assertThat(second.listMandates()).isEqualTo(401);
    assertThat(third.listMandates()).isEqualTo(401);
    List<Object> left =
        JsonPath.read(body(person.browser().send(get("/api/account/sessions"))), "$[*]");
    assertThat(left).hasSize(1);
  }

  /** FR-037: without recorded event password, passkeys and recovery codes stay unchanged. */
  @Test
  @DisplayName("ohne gespeichertes Ereignis keine Änderung an Passwort und Ersatzcodes")
  void noChangeWithoutEvent() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    reauthenticateFully(person.browser(), passkey);
    Object hashBefore = account(person.username()).get("passwordHash");
    Object codesBefore = account(person.username()).get("recoveryCodes");
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.PASSWORD_CHANGED, new IllegalStateException()))
        .when(eventLog)
        .record(
            argThat(event ->
                event.type() == SecurityEventType.PASSWORD_CHANGED
                    || event.type() == SecurityEventType.RECOVERY_CODES_REGENERATED));

    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.PASSWORD_CHANGED, new IllegalStateException()))
        .when(eventLog)
        .recordInTransaction(argThat(event -> event.type() == SecurityEventType.PASSWORD_CHANGED));

    MvcResult password =
        changePassword(person.browser(), IdentityTestSupport.OWN_PASSWORD, NEW_PASSWORD);
    MvcResult codes = person.browser().send(post("/api/account/recovery-codes"));

    assertThat(password.getResponse().getStatus()).isEqualTo(503);
    assertThat(codes.getResponse().getStatus()).isEqualTo(503);
    assertThat(account(person.username()).get("passwordHash")).isEqualTo(hashBefore);
    assertThat(account(person.username()).get("recoveryCodes")).isEqualTo(codesBefore);
  }

  /**
   * The public reference of a session: 128 bits of SHA-256 over a prefix and the session ID, in
   * Base64url (FR-052: the overview never shows a session ID).
   *
   * @param sessionId the session ID
   * @return the reference
   * @throws Exception if SHA-256 is missing
   */
  private static String reference(String sessionId) throws Exception {
    byte[] hash =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(("vera-session-ref:" + sessionId).getBytes(StandardCharsets.UTF_8));
    return java.util.Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(java.util.Arrays.copyOf(hash, 16));
  }

  /**
   * After a login the device is known, and the session counts its renewed logins on the path of
   * that device, not on the path shared by unknown devices (FR-003, FR-062; review of 2026-12-01).
   */
  @Test
  @DisplayName("erneute Anmeldung zählt auf dem Weg des nun bekannten Geräts")
  void sessionUsesPathOfRememberedDevice() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    for (int i = 0; i < 3; i++) {
      new LoginBrowser(mvc).login(person.username(), "falsches Passwort, lang");
    }

    assertThat(reauthenticate(person.browser(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
  }

  /**
   * A device whose record has expired but is not yet removed by the TTL index is remembered again
   * instead of failing the login (data-model.md: known_devices; review of 2026-12-01).
   */
  @Test
  @DisplayName("abgelaufenes, noch nicht entferntes Gerät wird erneut gemerkt")
  void expiredDeviceIsRememberedAgain() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    Person person = loggedIn(passkey);
    person.browser().logout();
    clock.advance(Duration.ofDays(181));

    LoginBrowser again = person.browser().sameDeviceNewSession();
    assertThat(again.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(again.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    assertThat(again.step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * While all hashing slots are busy, a renewed login gets the same answer as the login: try again
   * later (review of 2026-12-01).
   */
  @Test
  @DisplayName("ausgelastete Passwortprüfung: später erneut versuchen")
  void busyHashingAsksToTryLater() throws Exception {
    Person person = loggedIn(new SoftwarePasskey(LoginBrowser.ORIGIN));
    doThrow(new de.vera.next.identity.internal.PasswordHashing.HashingBusyException())
        .when(hashing)
        .matches(any(), any());

    MvcResult result =
        json(
            person.browser(),
            post("/api/account/reauthentication"),
            "{\"password\":\"" + IdentityTestSupport.OWN_PASSWORD + "\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(503);
    assertThat(result.getResponse().getContentAsString()).contains("TRY_AGAIN_LATER");
  }

  /**
   * A logged in person of the test.
   *
   * @param username the user name
   * @param browser the browser logged in with both factors
   */
  private record Person(String username, LoginBrowser browser) {}
}
