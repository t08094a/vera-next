package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Locking of accounts by administrators (003 tasks.md T023, US1, FR-005, FR-006, FR-015, FR-016,
 * SC-004, data-model.md: accounts.lock, Validierungsregeln, research R7, R13).
 */
class AccountLockIT extends RegistrationIntegrationTest {

  @Autowired private UsageLimiter limiter;

  private Administrator admin;

  /**
   * One logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * After a renewed login the lock takes effect: sessions end, known devices are forgotten, factors
   * and roles stay; the event names no note (US1-1, US1-2, US1-6, FR-006, SC-004). Mandates of
   * locked accounts: {@code ArchivingJobIT.archivesMandatesOfLockedAccounts}.
   */
  @Test
  @DisplayName(
      "Sperre nach erneuter Anmeldung: Sitzungen enden, Geräte vergessen, Faktoren bleiben")
  void locksAfterRenewal() throws Exception {
    Person person = person();
    LoginBrowser second = loginAgain(person);
    Document accountBefore = account(person.username());
    List<Document> passkeysBefore = passkeys(accountBefore);
    assertThat(count("known_devices", new Document("userId", person.uuid()))).isPositive();

    MvcResult withoutRenewal = lock(person.id(), "Verdacht auf Weitergabe");
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(withoutRenewal)).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(account(person.username()).containsKey("lock")).isFalse();

    admin.reauthenticate();
    MvcResult locked = lock(person.id(), "Verdacht auf Weitergabe");

    assertThat(locked.getResponse().getStatus()).isEqualTo(200);
    JsonNode body = json(locked);
    assertThat(body.path("locked").asBoolean()).isTrue();
    assertThat(body.path("lockNote").asString()).isEqualTo("Verdacht auf Weitergabe");
    assertThat(body.path("lockedBy").asString()).isEqualTo(admin.username());
    assertThat(person.browser().send(get("/api/account/sessions")).getResponse().getStatus())
        .isEqualTo(401);
    assertThat(second.step()).isEqualTo("ANONYMOUS");
    assertThat(count("known_devices", new Document("userId", person.uuid()))).isZero();
    Document accountAfter = account(person.username());
    Document lock = accountAfter.get("lock", Document.class);
    assertThat(lock.getString("lockedBy")).isEqualTo(adminId().toString());
    assertThat(lock.getString("note")).isEqualTo("Verdacht auf Weitergabe");
    assertThat(lock.getDate("lockedAt").toInstant()).isEqualTo(clock.instant());
    assertThat(accountAfter.getString("status")).isEqualTo("ACTIVE");
    assertThat(accountAfter.getString("passwordHash"))
        .isEqualTo(accountBefore.getString("passwordHash"));
    assertThat(accountAfter.get("recoveryCodes")).isEqualTo(accountBefore.get("recoveryCodes"));
    assertThat(accountAfter.get("roles")).isEqualTo(accountBefore.get("roles"));
    assertThat(passkeys(accountAfter)).isEqualTo(passkeysBefore);
    Document event = event("ACCOUNT_LOCKED");
    assertThat(event.get("userId")).isEqualTo(adminId());
    assertThat(event.getList("subjectIds", String.class)).containsExactly(person.id());
    assertThat(event.toJson()).doesNotContain("Verdacht");
  }

  /**
   * The note is required, at most 200 characters of the allowlist; unknown fields and fields of the
   * state are refused (data-model.md: Validierungsregeln).
   */
  @Test
  @DisplayName("Vermerk Pflicht und Allowlist, unbekannte Felder abgewiesen")
  void validatesNote() throws Exception {
    Person person = person();
    admin.reauthenticate();
    long rejectedBefore = events("INPUT_REJECTED");

    for (String body :
        List.of(
            "{}",
            "{\"note\":\"\"}",
            "{\"note\":\"" + "x".repeat(201) + "\"}",
            "{\"note\":\"<script>\"}",
            "{\"note\":\"Zeile\\nZeile\"}",
            "{\"note\":\"Verdacht\",\"status\":\"ACTIVE\"}",
            "{\"note\":\"Verdacht\",\"lock\":{}}",
            "{\"note\":{\"$ne\":\"\"}}")) {
      MvcResult result = lockWithBody(person.id(), body);
      assertThat(result.getResponse().getStatus()).as(body).isEqualTo(400);
    }

    assertThat(account(person.username()).containsKey("lock")).isFalse();
    assertThat(events("INPUT_REJECTED") - rejectedBefore).isEqualTo(8);
    assertThat(
            lock(person.id(), "Grund (siehe Akte 12/2026), bitte prüfen.")
                .getResponse()
                .getStatus())
        .isEqualTo(200);
  }

  /**
   * The own account is refused and the attempt recorded; path IDs of unknown accounts and accounts
   * before the approval are not found; a second lock conflicts (FR-001, FR-016).
   */
  @Test
  @DisplayName("eigenes Konto 403, unbekannte und nicht freigeschaltete Konten 404, doppelt 409")
  void refusesOwnUnknownAndLocked() throws Exception {
    Person person = person();
    Pending pending = pendingAccount();
    admin.reauthenticate();
    long deniedBefore = events("ACCESS_DENIED");

    MvcResult own = lock(adminId().toString(), "eigenes Konto");
    assertThat(own.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(own)).isEqualTo("OWN_ACCOUNT");
    assertThat(events("ACCESS_DENIED") - deniedBefore).isEqualTo(1);

    assertThat(lock(UUID.randomUUID().toString(), "unbekannt").getResponse().getStatus())
        .isEqualTo(404);
    assertThat(lock(pending.id(), "wartet").getResponse().getStatus()).isEqualTo(404);
    assertThat(lock("kein-uuid", "falsch").getResponse().getStatus()).isEqualTo(400);

    assertThat(lock(person.id(), "Verdacht").getResponse().getStatus()).isEqualTo(200);
    MvcResult again = lock(person.id(), "Verdacht");
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(again)).isEqualTo("ALREADY_LOCKED");
    assertThat(events("ACCOUNT_LOCKED")).isEqualTo(1);
  }

  /** A lock that cannot be recorded does not happen (FR-016, plan T-K15). */
  @Test
  @DisplayName("Ereignis nicht speicherbar → keine Sperre")
  void noLockWithoutEvent() throws Exception {
    Person person = person();
    admin.reauthenticate();

    try (var client = MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase("vera");
      database.runCommand(
          new Document("collMod", "security_events")
              .append("validator", new Document("type", new Document("$ne", "ACCOUNT_LOCKED")))
              .append("validationAction", "error"));
      try {
        MvcResult result = lock(person.id(), "Verdacht");
        assertThat(result.getResponse().getStatus()).isEqualTo(503);
      } finally {
        database.runCommand(
            new Document("collMod", "security_events").append("validator", new Document()));
      }
    }

    assertThat(account(person.username()).containsKey("lock")).isFalse();
    assertThat(person.browser().step()).isEqualTo("AUTHENTICATED");
  }

  /** The eleventh lock of a day is refused and recorded (FR-015). */
  @Test
  @DisplayName("11. Sperre am Tag → 429, protokolliert")
  void limitsLocksPerDay() throws Exception {
    Person person = person();
    admin.reauthenticate();
    for (int i = 0; i < 10; i++) {
      limiter.consume(UserId.of(adminId()), UsageKind.ACCOUNT_LOCK);
    }
    long exceededBefore = events("USAGE_LIMIT_EXCEEDED");

    MvcResult result = lock(person.id(), "Verdacht");

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(code(result)).isEqualTo("USAGE_LIMIT_EXCEEDED");
    assertThat(events("USAGE_LIMIT_EXCEEDED") - exceededBefore).isEqualTo(1);
    assertThat(account(person.username()).containsKey("lock")).isFalse();
  }

  /**
   * Sends {@code lockAccount} with a note.
   *
   * @param id the account ID in the path
   * @param note the note
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult lock(String id, String note) throws Exception {
    return lockWithBody(id, JSON.createObjectNode().put("note", note).toString());
  }

  /**
   * Sends {@code lockAccount} with a body.
   *
   * @param id the account ID in the path
   * @param body the JSON body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult lockWithBody(String id, String body) throws Exception {
    return admin.browser().sendJson(post("/api/admin/accounts/" + id + "/lock"), body);
  }

  /**
   * Reads the problem code.
   *
   * @param result the result
   * @return the code
   * @throws Exception if the body cannot be read
   */
  private static String code(MvcResult result) throws Exception {
    return json(result).path("code").asString();
  }

  /**
   * Returns the ID of the administrator.
   *
   * @return the account ID
   */
  private UUID adminId() {
    return account(admin.username()).get("_id", UUID.class);
  }

  /**
   * Reads the only event of a type.
   *
   * @param type the type
   * @return the event
   */
  private Document event(String type) {
    Document event =
        mongo.getCollection("security_events").find(new Document("type", type)).first();
    assertThat(event).isNotNull();
    return event;
  }

  /**
   * Reads the passkeys of an account.
   *
   * @param account the account document
   * @return the passkeys
   */
  private List<Document> passkeys(Document account) {
    return mongo
        .getCollection("passkeys")
        .find(new Document("userHandle", account.get("webAuthnUserHandle")))
        .into(new java.util.ArrayList<>());
  }

  /**
   * Counts documents.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the number
   */
  private long count(String collection, Document filter) {
    return mongo.getCollection(collection).countDocuments(filter);
  }

  /**
   * Creates a logged in trusted person.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  private Person person() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);
    return new Person(username, account(username).get("_id", UUID.class), browser, passkey);
  }

  /**
   * Logs a person in again in a second browser.
   *
   * @param person the person
   * @return the logged in browser
   * @throws Exception if a request fails
   */
  private LoginBrowser loginAgain(Person person) throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(person.passkey(), true, false);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
    return browser;
  }

  /**
   * A logged in person.
   *
   * @param username the user name
   * @param uuid the account ID
   * @param browser the browser
   * @param passkey the passkey
   */
  private record Person(String username, UUID uuid, LoginBrowser browser, SoftwarePasskey passkey) {

    /**
     * Returns the account ID as text.
     *
     * @return the ID
     */
    String id() {
      return uuid.toString();
    }
  }
}
