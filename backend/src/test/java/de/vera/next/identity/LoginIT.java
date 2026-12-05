package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.LoginThrottle;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.ResetSessionSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * Login with password and passkey or recovery code (tasks.md T040, FR-001 to FR-003, FR-037,
 * FR-053, FR-062, data-model.md: accounts.lastLoginAt, accounts.failedSinceLastLogin,
 * known_devices; 003 tasks.md T016: AuthState.resetExpiresAt, AuthState.notice).
 */
class LoginIT extends IdentityIntegrationTest {

  @Autowired private LoginThrottle throttle;

  @Autowired private AccountRepository accounts;

  @Autowired private MongoIndexedSessionRepository sessions;

  /** Password and own passkey give access and show the previous login (scenario 1, FR-053). */
  @Test
  @DisplayName("Passwort und Passkey: angemeldet, Hinweis auf letzte Anmeldung")
  void passwordAndPasskeyGrantAccess() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, "falsch und lang genug");

    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    JsonNode state = browser.state();
    assertThat(state.path("step").asString()).isEqualTo("AUTHENTICATED");
    assertThat(state.path("username").asString()).isEqualTo(username);
    assertThat(state.path("roles").get(0).asString()).isEqualTo("TRUSTED_PERSON");
    assertThat(state.path("roles").size()).isEqualTo(1);
    assertThat(state.path("previousLogin").path("at").isString()).isTrue();
    assertThat(state.path("previousLogin").path("failedAttemptsSince").asInt()).isEqualTo(1);
    assertThat(account(username).getInteger("failedSinceLastLogin")).isZero();
    assertThat(events("LOGIN_SUCCEEDED")).isEqualTo(2);
  }

  /** The password alone gives no access to mandate functions (scenario 2, FR-001). */
  @Test
  @DisplayName("Passwort allein ohne Zugriff")
  void passwordAloneGrantsNothing() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    assertThat(browser.perform(get("/api/mandates")).getResponse().getStatus()).isEqualTo(403);
    assertThat(events("LOGIN_PASSWORD_ACCEPTED")).isGreaterThanOrEqualTo(1);
  }

  /** The passkey alone, without password step, is refused (FR-001). */
  @Test
  @DisplayName("Passkey allein abgewiesen")
  void passkeyAloneRefused() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();

    assertThat(browser.loginWithPasskey(passkey, true, true)).isIn(401, 403);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
  }

  /** A foreign passkey after the own password gives no access (FR-001, ADR 0004). */
  @Test
  @DisplayName("fremder Passkey nach eigenem Passwort abgewiesen")
  void foreignPasskeyRefused() throws Exception {
    String victim = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    SoftwarePasskey attackerPasskey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    activeAccount(attackerPasskey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(victim, IdentityTestSupport.OWN_PASSWORD);

    assertThat(browser.loginWithPasskey(attackerPasskey, true, true)).isEqualTo(401);
    assertThat(browser.step()).isNotEqualTo("AUTHENTICATED");
    assertThat(browser.perform(get("/api/mandates")).getResponse().getStatus()).isIn(401, 403);
  }

  /** Wrong data and unknown accounts get the same neutral answer (scenario 3, FR-002). */
  @Test
  @DisplayName("neutrale Antwort, unbekannte Kennung verhält sich gleich")
  void neutralAnswers() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));

    String wrongPassword = body(username, "falsches Passwort, lang");
    String unknown = body("vp.gibt-es-nicht", "falsches Passwort, lang");

    assertThat(wrongPassword).isEqualTo(unknown);
    assertThat(events("LOGIN_FAILED")).isEqualTo(2);
  }

  /** From the third failure on, even correct data waits; afterwards it works (scenario 4). */
  @Test
  @DisplayName("ab dem 3. Fehlversuch Wartezeit, auch mit korrekten Angaben")
  void throttlesAfterThreeFailures() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);
    for (int i = 0; i < 3; i++) {
      browser.login(username, "falsches Passwort, lang");
    }

    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(401);
    assertThat(events("LOGIN_THROTTLED")).isEqualTo(1);
    clock.advance(Duration.ofSeconds(30));
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
  }

  /**
   * Parallel attempts on one path do not get past the waiting time: at most the free failures and
   * the one that starts the wait are checked, the others are throttled (FR-003; code review of
   * 2026-12-01).
   */
  @Test
  @DisplayName("parallele Fehlversuche umgehen die Wartezeit nicht")
  void parallelAttemptsAreThrottled() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    int attempts = 12;
    List<LoginBrowser> browsers = new java.util.ArrayList<>();
    for (int i = 0; i < attempts; i++) {
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      browsers.add(browser);
    }
    java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
    java.util.concurrent.ExecutorService pool =
        java.util.concurrent.Executors.newFixedThreadPool(attempts);
    List<java.util.concurrent.Future<Integer>> results = new java.util.ArrayList<>();
    for (LoginBrowser browser : browsers) {
      results.add(
          pool.submit(() -> {
            start.await();
            return browser.login(username, "falsches Passwort, lang");
          }));
    }
    start.countDown();
    for (java.util.concurrent.Future<Integer> result : results) {
      assertThat(result.get()).isEqualTo(401);
    }
    pool.shutdown();

    assertThat(events("LOGIN_FAILED")).isLessThanOrEqualTo(3);
    assertThat(
            events("LOGIN_FAILED") + events("LOGIN_THROTTLED") + events("LOGIN_CONCURRENT_ATTEMPT"))
        .isEqualTo(attempts);
  }

  /** An attacker on unknown devices does not block a known device (scenario 12, FR-062). */
  @Test
  @DisplayName("bekanntes Gerät wird durch Angriff von unbekannten Geräten nicht aufgehalten")
  void knownDeviceNotBlockedByAttacker() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = newAccount();
    LoginBrowser owner = new LoginBrowser(mvc);
    owner.completeInitialSetup(
        username, IdentityTestSupport.START_PASSWORD, IdentityTestSupport.OWN_PASSWORD, passkey);
    assertThat(owner.deviceCookie()).isNotNull();
    owner.logout();

    for (int i = 0; i < 5; i++) {
      new LoginBrowser(mvc).login(username, "falsches Passwort, lang");
    }

    assertThat(new LoginBrowser(mvc).login(username, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);
    LoginBrowser known = owner.sameDeviceNewSession();
    assertThat(known.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
  }

  /** Known devices are stored as hash only, with expiry (data-model.md: known_devices). */
  @Test
  @DisplayName("bekanntes Gerät nur als Hash gespeichert, mit Ablauf")
  void storesKnownDeviceAsHash() throws Exception {
    String username = newAccount();
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.completeInitialSetup(
        username,
        IdentityTestSupport.START_PASSWORD,
        IdentityTestSupport.OWN_PASSWORD,
        new SoftwarePasskey(LoginBrowser.ORIGIN));

    Document device = mongo.getCollection("known_devices").find().first();
    assertThat(device).isNotNull();
    assertThat(device.toJson()).doesNotContain(browser.deviceCookie().getValue());
    assertThat(device.get("tokenHash")).isNotNull();
    assertThat(device.get("lastSuccessAt")).isNotNull();
    assertThat(browser.deviceCookie().isHttpOnly()).isTrue();
  }

  /** A recovery code works once instead of the passkey (scenario 8, FR-003). */
  @Test
  @DisplayName("Ersatzcode statt Passkey, nur einmal verwendbar")
  void recoveryCodeOnce() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));

    LoginBrowser first = new LoginBrowser(mvc);
    first.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(first.useRecoveryCode(codes.getFirst())).isEqualTo(200);
    assertThat(first.step()).isEqualTo("AUTHENTICATED");
    assertThat(events("RECOVERY_CODE_USED")).isEqualTo(1);

    LoginBrowser second = new LoginBrowser(mvc);
    second.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(second.useRecoveryCode(codes.getFirst())).isEqualTo(401);
    assertThat(second.step()).isEqualTo("SECOND_FACTOR");
  }

  /** A passkey answer cannot be sent twice (FR-003). */
  @Test
  @DisplayName("Passkey-Antwort nur einmal verwendbar")
  void passkeyAnswerOnce() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    browser.logout();

    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    assertThat(browser.replayLastAssertion()).isEqualTo(401);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
  }

  /** Each login step gets a new session ID (session fixation). */
  @Test
  @DisplayName("neue Sitzungs-ID je Anmeldeschritt")
  void newSessionIdPerStep() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String anonymous =
        String.valueOf(browser.sessionCookie() == null ? null : browser.sessionCookie().getValue());

    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    String afterPassword = browser.sessionCookie().getValue();
    browser.loginWithPasskey(passkey, true, false);
    String afterPasskey = browser.sessionCookie().getValue();

    assertThat(afterPassword).isNotEqualTo(anonymous);
    assertThat(afterPasskey).isNotEqualTo(afterPassword);
  }

  /** If the successful login cannot be recorded, it is refused (FR-037). */
  @Test
  @DisplayName("ohne Protokoll der erfolgreichen Anmeldung keine Anmeldung")
  void refusesLoginWithoutEvent() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    try (var client = de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase("vera")
          .runCommand(
              new Document("collMod", "security_events")
                  .append("validator", new Document("type", new Document("$ne", "LOGIN_SUCCEEDED")))
                  .append("validationAction", "error"));
      try {
        assertThat(browser.loginWithPasskey(passkey, true, false)).isGreaterThanOrEqualTo(500);
        assertThat(browser.step()).isNotEqualTo("AUTHENTICATED");
      } finally {
        client
            .getDatabase("vera")
            .runCommand(
                new Document("collMod", "security_events").append("validator", new Document()));
      }
    }
  }

  /**
   * A login refused because its event cannot be recorded does not use up the recovery code (FR-037;
   * code review of 2026-12-01).
   */
  @Test
  @DisplayName("ohne Protokoll keine Anmeldung, der Ersatzcode bleibt gültig")
  void recoveryCodeKeptWithoutEvent() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    try (var client = de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase("vera")
          .runCommand(
              new Document("collMod", "security_events")
                  .append(
                      "validator", new Document("type", new Document("$ne", "RECOVERY_CODE_USED")))
                  .append("validationAction", "error"));
      try {
        assertThat(browser.useRecoveryCode(codes.getFirst())).isGreaterThanOrEqualTo(500);
        assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
      } finally {
        client
            .getDatabase("vera")
            .runCommand(
                new Document("collMod", "security_events").append("validator", new Document()));
      }
    }

    assertThat(browser.useRecoveryCode(codes.getFirst())).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * A code whose use is already recorded is not restored when the login event fails; the log never
   * shows a use of a code that stays valid (FR-037, code review of 2026-12-01).
   */
  @Test
  @DisplayName("protokollierter Ersatzcode bleibt verbraucht, wenn das Anmeldeereignis fehlt")
  void recordedCodeStaysUsed() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    try (var client = de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase("vera");
      database.runCommand(
          new Document("collMod", "security_events")
              .append("validator", new Document("type", new Document("$ne", "LOGIN_SUCCEEDED")))
              .append("validationAction", "error"));
      try {
        assertThat(browser.useRecoveryCode(codes.getFirst())).isEqualTo(503);
      } finally {
        database.runCommand(
            new Document("collMod", "security_events").append("validator", new Document()));
      }
    }

    assertThat(events("RECOVERY_CODE_USED")).isEqualTo(1);
    assertThat(browser.useRecoveryCode(codes.getFirst())).isEqualTo(401);
  }

  /**
   * If restoring the code fails as well, the answer still says that the event was not recorded
   * (FR-037, code review of 2026-12-01).
   */
  @Test
  @DisplayName("misslungene Rückgabe des Ersatzcodes verdeckt den Protokollfehler nicht")
  void failedRestoreKeepsAnswer() throws Exception {
    String username = newAccount();
    List<String> codes =
        new LoginBrowser(mvc)
            .completeInitialSetup(
                username,
                IdentityTestSupport.START_PASSWORD,
                IdentityTestSupport.OWN_PASSWORD,
                new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);

    try (var client = de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase("vera");
      database.runCommand(
          new Document("collMod", "security_events")
              .append("validator", new Document("type", new Document("$ne", "RECOVERY_CODE_USED")))
              .append("validationAction", "error"));
      // After the use one code fewer is valid; putting it back violates the validator.
      database.runCommand(
          new Document("collMod", "accounts")
              .append(
                  "validator",
                  new Document("recoveryCodes.hashes", new Document("$size", codes.size() - 1)))
              .append("validationAction", "error"));
      try {
        var result = browser.useRecoveryCodeResult(codes.getFirst());
        assertThat(result.getResponse().getStatus()).isEqualTo(503);
        assertThat(result.getResponse().getContentAsString())
            .contains("SECURITY_EVENT_NOT_RECORDED");
      } finally {
        database.runCommand(
            new Document("collMod", "security_events").append("validator", new Document()));
        database.runCommand(
            new Document("collMod", "accounts").append("validator", new Document()));
      }
    }
  }

  /**
   * An attempt while another one on the same path is checked is rejected with the neutral answer,
   * but recorded as concurrent, not as throttled (FR-003, code review of 2026-12-01).
   */
  @Test
  @DisplayName("gleichzeitiger Versuch wird eigens protokolliert")
  void concurrentAttemptIsRecordedAsSuch() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    LoginThrottle.Start running =
        throttle.tryStart(accountKey(username), LoginThrottle.UNKNOWN_DEVICE);
    assertThat(running.started()).isTrue();

    assertThat(new LoginBrowser(mvc).login(username, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);

    assertThat(events("LOGIN_CONCURRENT_ATTEMPT")).isEqualTo(1);
    assertThat(events("LOGIN_THROTTLED")).isZero();
  }

  /**
   * The notice of an unlock appears only after a complete login, with the times of the last lock
   * (003 tasks.md T016, FR-009, contracts/openapi.yaml: AuthState.notice).
   */
  @Test
  @DisplayName("Hinweis auf Entsperrung nur in AUTHENTICATED, mit Zeitraum der Sperre")
  void unlockNoticeOnlyWhenAuthenticated() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    java.time.Instant lockedAt = clock.instant().minus(Duration.ofDays(2));
    java.time.Instant unlockedAt = clock.instant().minus(Duration.ofDays(1));
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document(
                "$set",
                new Document("unlockNoticePending", true)
                    .append(
                        "lastLock",
                        new Document("lockedAt", java.util.Date.from(lockedAt))
                            .append("unlockedAt", java.util.Date.from(unlockedAt)))));
    LoginBrowser browser = new LoginBrowser(mvc);

    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.state().has("notice")).isFalse();
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    JsonNode notice = browser.state().path("notice");
    assertThat(notice.path("kind").asString()).isEqualTo("UNLOCKED");
    assertThat(notice.path("lockedAt").asString()).isEqualTo(lockedAt.toString());
    assertThat(notice.path("unlockedAt").asString()).isEqualTo(unlockedAt.toString());
    assertThat(browser.state().has("resetExpiresAt")).isFalse();
  }

  /**
   * The end of a reset and the user name appear in both steps of the reset, not in other steps (003
   * tasks.md T016, FR-013, contracts/openapi.yaml: AuthState.resetExpiresAt).
   */
  @Test
  @DisplayName("Frist der Neueinrichtung nur in RESET_*")
  void resetDeadlineOnlyInReset() throws Exception {
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    java.time.Instant deadline = clock.instant().plus(Duration.ofMinutes(60));
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document(
                "$set",
                new Document("status", "RESET_PENDING")
                    .append(
                        "reset",
                        new Document("pendingPasswordHash", "x")
                            .append("expiresAt", java.util.Date.from(deadline)))));
    de.vera.next.identity.internal.Account account = accounts.findByUsername(username);
    assertThat(account).isNotNull();
    LoginBrowser password = new LoginBrowser(mvc);
    LoginBrowser passkey = new LoginBrowser(mvc);
    ResetSessionSupport.resetPassword(
        sessions, password, java.util.UUID.randomUUID(), account.id().value(), deadline);
    ResetSessionSupport.resetPasskey(
        sessions, passkey, account, java.util.UUID.randomUUID(), deadline, clock.instant());

    for (LoginBrowser browser : List.of(password, passkey)) {
      JsonNode state = browser.state();
      assertThat(state.path("step").asString()).startsWith("RESET_");
      assertThat(state.path("resetExpiresAt").asString()).isEqualTo(deadline.toString());
      assertThat(state.path("username").asString()).isEqualTo(username);
      assertThat(state.path("roles").size()).isZero();
      assertThat(state.has("notice")).isFalse();
    }
    assertThat(new LoginBrowser(mvc).state().has("resetExpiresAt")).isFalse();
  }

  /**
   * Computes the throttle key of a user name like the login does.
   *
   * @param username the user name
   * @return the hexadecimal SHA-256 of the lower case name
   * @throws Exception if SHA-256 is missing
   */
  private static String accountKey(String username) throws Exception {
    return java.util.HexFormat.of()
        .formatHex(
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(
                    username
                        .toLowerCase(java.util.Locale.ROOT)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  }

  /**
   * Sends a login and returns the body without the per-request correlation ID.
   *
   * @param username user name
   * @param password password
   * @return status and body
   * @throws Exception if the request fails
   */
  private String body(String username, String password) throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    var result =
        browser.send(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/api/auth/login")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    return result.getResponse().getStatus()
        + " "
        + result.getResponse().getContentAsString().replaceAll("\"correlationId\":\"[^\"]*\"", "");
  }
}
