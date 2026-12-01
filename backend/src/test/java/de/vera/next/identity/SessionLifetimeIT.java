package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** Session limits and logout (tasks.md T041, FR-004, FR-009, FR-038, FR-057, FR-062, SC-011). */
class SessionLifetimeIT extends IdentityIntegrationTest {

  @Autowired private MongoIndexedSessionRepository sessions;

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
    assertThat(browser.perform(get("/api/mandates")).getResponse().getStatus()).isEqualTo(401);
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
    assertThat(thief.perform(get("/api/mandates")).getResponse().getStatus()).isEqualTo(401);
  }

  /** A disabled account loses all sessions with the next request (scenario 11, FR-038). */
  @Test
  @DisplayName("gesperrtes Konto beendet alle Sitzungen mit der nächsten Anfrage")
  void disabledAccountEndsSessions() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser first = loggedIn(username, passkey);
    LoginBrowser second = loggedIn(username, passkey);

    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document("$set", new Document("status", "DISABLED")));

    assertThat(first.step()).isEqualTo("ANONYMOUS");
    assertThat(second.perform(get("/api/mandates")).getResponse().getStatus()).isEqualTo(401);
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
