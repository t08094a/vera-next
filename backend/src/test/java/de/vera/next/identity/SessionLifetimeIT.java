package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.ResetSessionSupport;
import de.vera.next.support.SoftwarePasskey;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Session limits and logout (tasks.md T041, FR-004, FR-009, FR-038, FR-057, FR-062, SC-011; 003
 * tasks.md T014, FR-006, FR-011, FR-013).
 */
class SessionLifetimeIT extends IdentityIntegrationTest {

  @Autowired private MongoIndexedSessionRepository sessions;

  @Autowired private AccountRepository accounts;

  /**
   * The AuthState names the hard end 8 hours after the login, so the warning is right after a
   * reload (025 FR-013, research R6).
   */
  @Test
  @DisplayName("025: AuthState nennt das Ende nach 8 Stunden")
  void namesHardEnd() throws Exception {
    java.time.Instant loginAt = clock.instant();
    LoginBrowser browser = loggedIn();
    clock.advance(Duration.ofMinutes(5));

    String endsAt = browser.state().path("sessionEndsAt").asString();

    assertThat(java.time.Instant.parse(endsAt)).isEqualTo(loginAt.plus(Duration.ofHours(8)));
  }

  /**
   * A login after a session that ended without logout reports it; after a logout it does not (025
   * FR-005, research R5).
   */
  @Test
  @DisplayName("025: vorige Sitzung ohne Abmelden beendet → previousSessionExpired")
  void reportsExpiredPreviousSession() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser first = loggedIn(username, passkey);
    clock.advance(Duration.ofMinutes(1));
    assertThat(first.logout().getResponse().getStatus()).isEqualTo(204);
    clock.advance(Duration.ofMinutes(1));
    LoginBrowser second = loggedIn(username, passkey);
    assertThat(second.state().path("previousSessionExpired").asBoolean()).isFalse();
    clock.advance(Duration.ofMinutes(20));

    LoginBrowser afterExpiry = loggedIn(username, passkey);
    assertThat(afterExpiry.state().path("previousSessionExpired").asBoolean()).isTrue();
    assertThat(afterExpiry.logout().getResponse().getStatus()).isEqualTo(204);
    clock.advance(Duration.ofMinutes(1));

    LoginBrowser afterLogout = loggedIn(username, passkey);
    assertThat(afterLogout.state().path("previousSessionExpired").asBoolean()).isFalse();
  }

  /**
   * Logging out during the login steps does not count as logging out of the expired session, so the
   * return to the last draft still works (025 FR-005, code review).
   */
  @Test
  @DisplayName("025: Abmelden während der Anmeldung zählt nicht als Abmelden der abgelaufenen")
  void logoutDuringLoginKeepsExpiry() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    loggedIn(username, passkey);
    clock.advance(Duration.ofMinutes(20));

    LoginBrowser halfway = new LoginBrowser(mvc);
    assertThat(halfway.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(halfway.logout().getResponse().getStatus()).isEqualTo(204);
    clock.advance(Duration.ofMinutes(1));

    LoginBrowser complete = loggedIn(username, passkey);
    assertThat(complete.state().path("previousSessionExpired").asBoolean()).isTrue();
  }

  /** A request that only read the session does not undo what a parallel request stored in it. */
  @Test
  @DisplayName("parallele Anfrage überschreibt den Passwortschritt der Sitzung nicht")
  void parallelRequestKeepsAttributes() throws Exception {
    LoginBrowser browser = loggedIn();
    String id = browser.sessionCookie().getValue();
    MongoSession reading = sessions.findById(id);
    MongoSession renewing = sessions.findById(id);
    renewing.setAttribute("vera.reauth.passwordAt", clock.instant().toString());
    sessions.save(renewing);

    reading.setLastAccessedTime(Instant.now());
    sessions.save(reading);

    String stored = sessions.findById(id).getAttribute("vera.reauth.passwordAt");
    assertThat(stored).isNotNull();
  }

  /** After 15 minutes without activity the session has ended (FR-004). */
  @Test
  @DisplayName("Sitzung endet nach 15 Minuten Inaktivität")
  void endsAfterInactivity() throws Exception {
    LoginBrowser browser = loggedIn();
    String id = browser.sessionCookie().getValue();
    MongoSession session = sessions.findById(id);
    assertThat(session).isNotNull();
    session.setLastAccessedTime(Instant.now().minus(Duration.ofMinutes(16)));
    sessions.save(session);

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(browser.listMandates()).isEqualTo(401);
  }

  /** Activity keeps the session alive, but never longer than 8 hours (scenario 10, FR-004). */
  @Test
  @DisplayName("spätestens 8 Stunden nach der Anmeldung endet die Sitzung")
  void endsAfterEightHours() throws Exception {
    LoginBrowser browser = loggedIn();
    clock.advance(Duration.ofHours(7).plusMinutes(59));
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");

    clock.advance(Duration.ofMinutes(1));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
  }

  /** Logout deletes the session cookie, keeps the device cookie and clears caches (FR-062). */
  @Test
  @DisplayName("Abmelden löscht Sitzungs-Cookie, nicht das Geräte-Cookie")
  void logoutKeepsDevice() throws Exception {
    LoginBrowser browser = loggedIn();
    Cookie device = browser.deviceCookie();

    MvcResult logout = browser.logout();

    assertThat(logout.getResponse().getStatus()).isEqualTo(204);
    Cookie deleted = logout.getResponse().getCookie(LoginBrowser.SESSION_COOKIE);
    assertThat(deleted).isNotNull();
    assertThat(deleted.getMaxAge()).isZero();
    assertThat(logout.getResponse().getCookie(LoginBrowser.DEVICE_COOKIE)).isNull();
    assertThat(logout.getResponse().getHeader("Clear-Site-Data"))
        .contains("\"cache\"")
        .contains("\"storage\"")
        .doesNotContain("cookies");
    assertThat(browser.deviceCookie()).isEqualTo(device);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(events("LOGOUT")).isEqualTo(1);
  }

  /** An old session cookie is useless after logout (scenario 5). */
  @Test
  @DisplayName("alte Sitzung nach dem Abmelden wertlos")
  void oldSessionUselessAfterLogout() throws Exception {
    LoginBrowser browser = loggedIn();
    Cookie old = browser.sessionCookie();
    browser.logout();

    LoginBrowser thief = new LoginBrowser(mvc);
    thief.useSessionCookie(old);

    assertThat(thief.step()).isEqualTo("ANONYMOUS");
    assertThat(thief.listMandates()).isEqualTo(401);
  }

  /**
   * A locked account loses all sessions with the next request (scenario 11, FR-038; 003 FR-006,
   * tasks.md T014).
   */
  @Test
  @DisplayName("gesperrtes Konto beendet alle Sitzungen mit der nächsten Anfrage")
  void lockedAccountEndsSessions() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser first = loggedIn(username, passkey);
    LoginBrowser second = loggedIn(username, passkey);

    setAccount(username, new Document("lock", lock()));

    assertThat(first.step()).isEqualTo("ANONYMOUS");
    assertThat(second.listMandates()).isEqualTo(401);
  }

  /** An account waiting for a reset loses all sessions with the next request (003 FR-011). */
  @Test
  @DisplayName("Konto mit ausstehendem Zurücksetzen beendet alle Sitzungen")
  void resetPendingEndsSessions() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = loggedIn(username, passkey);

    setAccount(username, new Document("status", "RESET_PENDING"));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(browser.perform(get("/api/account/sessions")).getResponse().getStatus())
        .isEqualTo(401);
  }

  /**
   * A locked account passes the password step like an active one and keeps that session until the
   * second factor, so the first answer reveals nothing (003 FR-007, research R8).
   */
  @Test
  @DisplayName("gesperrtes Konto: Passwortschritt wie aktiv, Sitzung bis zum zweiten Faktor")
  void lockedAccountReachesSecondFactor() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    setAccount(username, new Document("lock", lock()));
    LoginBrowser browser = new LoginBrowser(mvc);

    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);

    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
  }

  /**
   * A session of a running reset continues until the deadline of the reset and ends at once when
   * the account is locked (003 FR-013, research R6).
   */
  @Test
  @DisplayName("Neueinrichtung läuft bis zur Frist, Sperre beendet sie sofort")
  void resetSessionEndsAtDeadlineOrLock() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String expiring = activeAccount(passkey);
    String locking = activeAccount(passkey);
    LoginBrowser first = inResetPasskey(expiring);
    LoginBrowser second = inResetPasskey(locking);
    assertThat(first.step()).isEqualTo("RESET_PASSKEY");

    // Each request extends the reset by at most 15 minutes, never past the deadline.
    for (int i = 0; i < 4; i++) {
      clock.advance(Duration.ofMinutes(14));
      assertThat(first.step()).isEqualTo("RESET_PASSKEY");
    }
    clock.advance(Duration.ofMinutes(3));
    assertThat(first.step()).isEqualTo("RESET_PASSKEY");
    setAccount(locking, new Document("lock", lock()));
    assertThat(second.step()).isEqualTo("ANONYMOUS");

    clock.advance(Duration.ofMinutes(1));
    assertThat(first.step()).isEqualTo("ANONYMOUS");
  }

  /**
   * Puts an account into a reset after its new password, with a deadline of 60 minutes.
   *
   * @param username the user name
   * @return a browser in step RESET_PASSKEY
   * @throws Exception if a request fails
   */
  private LoginBrowser inResetPasskey(String username) throws Exception {
    Instant deadline = clock.instant().plus(Duration.ofMinutes(60));
    setAccount(
        username,
        new Document("status", "RESET_PENDING")
            .append(
                "reset",
                new Document("pendingPasswordHash", "x")
                    .append("expiresAt", java.util.Date.from(deadline))));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    Account account = accounts.findByUsername(username);
    assertThat(account).isNotNull();
    ResetSessionSupport.resetPasskey(
        sessions, browser, account, UUID.randomUUID(), deadline, clock.instant());
    return browser;
  }

  /**
   * A lock by an invented administrator (003 data-model.md: accounts.lock).
   *
   * @return the stored sub-document
   */
  private Document lock() {
    return new Document("lockedAt", java.util.Date.from(clock.instant()))
        .append("lockedBy", UUID.randomUUID().toString())
        .append("note", "Verdacht");
  }

  /**
   * Changes stored fields of an account directly.
   *
   * @param username the user name
   * @param set the fields to set
   */
  private void setAccount(String username, Document set) {
    mongo
        .getCollection("accounts")
        .updateOne(new Document("username", username), new Document("$set", set));
  }

  /** A rejected account ends all its sessions with the next request (002 FR-017, T017). */
  @Test
  @DisplayName("abgelehntes Konto beendet alle Sitzungen mit der nächsten Anfrage")
  void rejectedAccountEndsSessions() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = loggedIn(username, passkey);
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document("$set", new Document("status", "PENDING_APPROVAL")));
    assertThat(browser.step()).isEqualTo("AWAITING_APPROVAL");

    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document("$set", new Document("status", "REJECTED")));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(browser.perform(get("/api/account/sessions")).getResponse().getStatus())
        .isEqualTo(401);
  }

  /** Session IDs carry 256 bits, CSRF tokens 128 bits of randomness (FR-057). */
  @Test
  @DisplayName("Sitzungs-ID 256 Bit, CSRF-Token 128 Bit")
  void randomValuesHaveEnoughBits() throws Exception {
    LoginBrowser browser = loggedIn();
    Cookie csrfCookie = browser.csrfCookie();

    assertThat(Base64.getUrlDecoder().decode(browser.sessionCookie().getValue())).hasSize(32);
    assertThat(csrfCookie).isNotNull();
    assertThat(Base64.getUrlDecoder().decode(csrfCookie.getValue())).hasSize(16);
  }

  /** State-changing requests without CSRF token are refused (FR-042). */
  @Test
  @DisplayName("Anfrage ohne CSRF-Token abgewiesen")
  void requiresCsrfToken() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);

    MvcResult result =
        browser.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"username\":\""
                        + username
                        + "\",\"password\":\""
                        + IdentityTestSupport.OWN_PASSWORD
                        + "\"}"));

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
  }

  /** A passkey answer for another origin or relying party is refused (FR-009, SC-011). */
  @Test
  @DisplayName("Passkey-Antwort einer anderen Instanz abgewiesen")
  void refusesOtherInstancePasskey() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    MvcResult options = browser.send(post("/webauthn/authenticate/options"));
    String otherInstance =
        passkey.authenticateFromOrigin(
            "https://andere-instanz.example", options.getResponse().getContentAsString());

    MvcResult login =
        browser.send(
            post("/login/webauthn").contentType(MediaType.APPLICATION_JSON).content(otherInstance));

    assertThat(login.getResponse().getStatus()).isEqualTo(401);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
  }

  /** A session cookie of another instance is unknown here (FR-009, SC-011). */
  @Test
  @DisplayName("Sitzungs-Cookie einer anderen Instanz abgewiesen")
  void refusesOtherInstanceSession() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.useSessionCookie(
        new Cookie(
            LoginBrowser.SESSION_COOKIE,
            Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32])));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
  }

  /**
   * Logs a new active account in with both factors.
   *
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser loggedIn() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    return loggedIn(activeAccount(passkey), passkey);
  }

  /**
   * Logs an account in with both factors in a new browser.
   *
   * @param username the user name
   * @param passkey the passkey of the account
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser loggedIn(String username, SoftwarePasskey passkey) throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    return browser;
  }
}
