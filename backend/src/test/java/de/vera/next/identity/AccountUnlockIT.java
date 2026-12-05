package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Unlocking of accounts, the notice after an unlock and the access history (003 tasks.md T054, US3,
 * FR-009, FR-017, FR-020, data-model.md: accounts.lastLock, accounts.unlockNoticePending, research
 * R9).
 */
class AccountUnlockIT extends ResetIntegrationTest {

  /**
   * After a renewed login the lock ends: note and actor deleted, last lock period and notice set,
   * known devices stay forgotten (US3-1, FR-009).
   */
  @Test
  @DisplayName("Entsperren nach erneuter Anmeldung: Vermerk weg, lastLock und Hinweis gesetzt")
  void unlocksAfterRenewal() throws Exception {
    Person person = person();
    Instant lockedAt = clock.instant();
    lock(person);
    clock.advance(Duration.ofMinutes(6));

    MvcResult withoutRenewal = unlock(person.id());
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(withoutRenewal)).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(account(person.username()).containsKey("lock")).isTrue();

    admin.reauthenticate();
    MvcResult unlocked = unlock(person.id());

    assertThat(unlocked.getResponse().getStatus()).isEqualTo(200);
    JsonNode body = json(unlocked);
    assertThat(body.path("locked").asBoolean()).isFalse();
    assertThat(body.path("status").asString()).isEqualTo("ACTIVE");
    Document account = account(person.username());
    assertThat(account.containsKey("lock")).isFalse();
    assertThat(account.toJson()).doesNotContain("Verdacht");
    Document lastLock = account.get("lastLock", Document.class);
    assertThat(lastLock.keySet()).containsExactlyInAnyOrder("lockedAt", "unlockedAt");
    assertThat(lastLock.getDate("lockedAt").toInstant()).isEqualTo(lockedAt);
    assertThat(lastLock.getDate("unlockedAt").toInstant()).isEqualTo(clock.instant());
    assertThat(account.getBoolean("unlockNoticePending")).isTrue();
    Document event = eventsOf("ACCOUNT_UNLOCKED").getFirst();
    assertThat(event.get("userId")).isEqualTo(adminId());
    assertThat(event.getList("subjectIds", String.class)).containsExactly(person.id());
    assertThat(count("known_devices", new Document("userId", person.uuid()))).isZero();

    MvcResult again = unlock(person.id());
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(again)).isEqualTo("NOT_LOCKED");
    assertThat(eventsOf("ACCOUNT_UNLOCKED")).hasSize(1);
  }

  /**
   * The next complete login works with the old factors and shows the notice once, until it is
   * acknowledged (US3-2, FR-009).
   */
  @Test
  @DisplayName("Anmeldung danach gelingt; Hinweis bis zur Quittung, danach nicht mehr")
  void showsNoticeUntilAcknowledged() throws Exception {
    Person person = person();
    lock(person);
    unlock(person.id());

    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.state().has("notice")).isFalse();
    assertThat(browser.loginWithPasskey(person.passkey(), true, false)).isEqualTo(200);

    JsonNode notice = browser.state().path("notice");
    assertThat(notice.path("lockedAt").asString()).isNotEmpty();
    assertThat(notice.path("unlockedAt").asString()).isNotEmpty();
    assertThat(notice.toString()).doesNotContain("Verdacht").doesNotContain(admin.username());
    assertThat(browser.state().has("notice")).isTrue();

    MvcResult acknowledged = browser.send(post("/api/account/notice/acknowledgement"));

    assertThat(acknowledged.getResponse().getStatus()).isEqualTo(204);
    assertThat(browser.state().has("notice")).isFalse();
    assertThat(account(person.username()).containsKey("unlockNoticePending")).isFalse();
    assertThat(browser.send(post("/api/account/notice/acknowledgement")).getResponse().getStatus())
        .isEqualTo(204);
  }

  /**
   * An account locked while its reset was pending waits for the reset again; its code still works
   * (US3-3).
   */
  @Test
  @DisplayName("gesperrt während Zurücksetzen ausstand → wieder RESET_PENDING, Code verwendbar")
  void returnsToResetPending() throws Exception {
    Person person = person();
    String value = resetCode(person);
    lock(person);

    MvcResult unlocked = unlock(person.id());

    assertThat(unlocked.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(unlocked).path("status").asString()).isEqualTo("RESET_PENDING");
    assertThat(account(person.username()).getString("status")).isEqualTo("RESET_PENDING");
    completeReset(person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertThat(account(person.username()).getString("status")).isEqualTo("ACTIVE");
  }

  /** The own account, unknown accounts and accounts that are not locked are refused (US3-4). */
  @Test
  @DisplayName("eigenes, unbekanntes und nicht gesperrtes Konto abgewiesen")
  void refusesInvalidTargets() throws Exception {
    Person person = person();
    admin.reauthenticate();
    long deniedBefore = events("ACCESS_DENIED");

    MvcResult own = unlock(adminId().toString());
    assertThat(own.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(own)).isEqualTo("OWN_ACCOUNT");
    assertThat(events("ACCESS_DENIED") - deniedBefore).isEqualTo(1);
    assertThat(unlock(UUID.randomUUID().toString()).getResponse().getStatus()).isEqualTo(404);
    MvcResult notLocked = unlock(person.id());
    assertThat(notLocked.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(notLocked)).isEqualTo("NOT_LOCKED");
    assertThat(account(person.username()).containsKey("lastLock")).isFalse();
  }

  /** An unlock that cannot be recorded does not happen (FR-016). */
  @Test
  @DisplayName("Ereignis nicht speicherbar → keine Entsperrung")
  void noUnlockWithoutEvent() throws Exception {
    Person person = person();
    lock(person);

    refusingEvents(
        "ACCOUNT_UNLOCKED",
        () -> assertThat(unlock(person.id()).getResponse().getStatus()).isEqualTo(503));

    Document account = account(person.username());
    assertThat(account.containsKey("lock")).isTrue();
    assertThat(account.containsKey("lastLock")).isFalse();
    assertThat(account.containsKey("unlockNoticePending")).isFalse();
  }

  /**
   * The access history shows the last reset and the last lock period, without note and actor
   * (FR-020).
   */
  @Test
  @DisplayName("Zugangsverlauf mit letzter Neueinrichtung und letztem Sperrzeitraum")
  void showsAccessHistory() throws Exception {
    Person person = person();
    assertThat(history(person.browser()).toString())
        .isEqualTo("{\"lastResetAt\":null,\"lastLock\":null}");
    String value = resetCode(person);
    Completed completed =
        completeReset(person.username(), value, new SoftwarePasskey(LoginBrowser.ORIGIN));
    Instant resetAt = clock.instant();
    clock.advance(Duration.ofMinutes(1));
    lock(person);
    clock.advance(Duration.ofMinutes(2));
    unlock(person.id());

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(person.username(), NEW_PASSWORD);
    browser.loginWithPasskey(completed.passkey(), true, false);
    JsonNode history = history(browser);

    assertThat(history.path("lastResetAt").asString()).isEqualTo(resetAt.toString());
    assertThat(history.path("lastLock").path("lockedAt").asString())
        .isEqualTo(resetAt.plus(Duration.ofMinutes(1)).toString());
    assertThat(history.path("lastLock").path("unlockedAt").asString())
        .isEqualTo(clock.instant().toString());
    assertThat(history.toString()).doesNotContain("Verdacht").doesNotContain(admin.username());
    assertThat(history.path("lastLock").size()).isEqualTo(2);
  }

  /**
   * Locks an account with a renewed login of the administrator.
   *
   * @param person the account
   * @throws Exception if the request fails
   */
  private void lock(Person person) throws Exception {
    admin.reauthenticate();
    MvcResult locked =
        admin
            .browser()
            .sendJson(
                post("/api/admin/accounts/" + person.id() + "/lock"),
                JSON.createObjectNode().put("note", "Verdacht").toString());
    assertThat(locked.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Sends {@code unlockAccount} as the administrator.
   *
   * @param id the account ID in the path
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult unlock(String id) throws Exception {
    return admin.browser().send(post("/api/admin/accounts/" + id + "/unlock"));
  }

  /**
   * Reads the access history of a logged in browser.
   *
   * @param browser the browser
   * @return the history
   * @throws Exception if the request fails
   */
  private static JsonNode history(LoginBrowser browser) throws Exception {
    MvcResult result = browser.send(get("/api/account/access-history"));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    return json(result);
  }
}
