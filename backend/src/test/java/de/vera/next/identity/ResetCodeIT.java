package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.registration.RegistrationExpiryJob;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Reset codes created and revoked by administrators, and their expiry (003 tasks.md T034, US2,
 * FR-010, FR-011, FR-015, FR-016, FR-017, data-model.md: invitations, invitation_counter).
 */
class ResetCodeIT extends ResetIntegrationTest {

  @Autowired private UsageLimiter limiter;

  @Autowired private RegistrationExpiryJob job;

  @MockitoSpyBean private RoleChanges roleChangesSpy;

  /**
   * After a renewed login the code is created: value only in the answer, account waits for its
   * reset, sessions end, devices are forgotten, the event names account and code (US2-1, FR-010,
   * FR-011).
   */
  @Test
  @DisplayName("Erzeugen nach erneuter Anmeldung: RESET_PENDING, Sitzungen enden, Wert nur in 201")
  void createsAfterRenewal() throws Exception {
    Person person = person();

    MvcResult withoutRenewal = createCode(person.id());
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(withoutRenewal)).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult created = createCode(person.id());

    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    JsonNode body = json(created);
    String value = body.path("code").asString();
    assertThat(value).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");
    assertThat(body.path("expiresAt").asString())
        .isEqualTo(clock.instant().plus(Duration.ofHours(24)).toString());
    assertThat(body.path("account").path("status").asString()).isEqualTo("RESET_PENDING");
    assertThat(account(person.username()).getString("status")).isEqualTo("RESET_PENDING");
    assertThat(person.browser().send(get("/api/account/sessions")).getResponse().getStatus())
        .isEqualTo(401);
    assertThat(count("known_devices", new Document("userId", person.uuid()))).isZero();
    Document stored = storedCode(value);
    assertThat(stored.getString("kind")).isEqualTo("RESET");
    assertThat(stored.getString("status")).isEqualTo("OPEN");
    assertThat(stored.get("accountId")).isEqualTo(person.uuid());
    assertThat(stored.toJson()).doesNotContain(value).doesNotContain(value.replace("-", ""));
    Document event = eventsOf("RESET_CODE_CREATED").getFirst();
    assertThat(event.get("userId")).isEqualTo(adminId());
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(person.id(), stored.get("_id").toString());
    assertThat(event.toJson()).doesNotContain(value.replace("-", ""));
    // Factors stay until the completion.
    assertThat(passkeys(person.username())).hasSize(1);
    assertThat(account(person.username()).containsKey("recoveryCodes")).isTrue();
  }

  /**
   * A second code replaces the first: status, time and retention, the event names the old one
   * (FR-010, FR-016, FR-017).
   */
  @Test
  @DisplayName("zweiter Code ersetzt den ersten: REPLACED mit replacedAt, retainUntil, Verweis")
  void replacesOpenCode() throws Exception {
    Person person = person();
    String first = resetCode(person);
    clock.advance(Duration.ofMinutes(5));

    String second = resetCode(person);

    Document old = storedCode(first);
    assertThat(old.getString("status")).isEqualTo("REPLACED");
    assertThat(old.getDate("replacedAt").toInstant()).isEqualTo(clock.instant());
    assertThat(old.getDate("retainUntil").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofDays(730)));
    assertThat(storedCode(second).getString("status")).isEqualTo("OPEN");
    Document event = eventsOf("RESET_CODE_CREATED").getLast();
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(
            person.id(), storedCode(second).get("_id").toString(), old.get("_id").toString());
  }

  /** The own account is refused and recorded (FR-010). */
  @Test
  @DisplayName("eigenes Konto → 403 OWN_ACCOUNT mit ACCESS_DENIED")
  void refusesOwnAccount() throws Exception {
    admin.reauthenticate();
    long deniedBefore = events("ACCESS_DENIED");

    MvcResult own = createCode(adminId().toString());

    assertThat(own.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(own)).isEqualTo("OWN_ACCOUNT");
    assertThat(events("ACCESS_DENIED") - deniedBefore).isEqualTo(1);
    assertThat(account(admin.username()).getString("status")).isEqualTo("ACTIVE");
    assertThat(createCode(UUID.randomUUID().toString()).getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * The last capable administrator is not reset by an administrator; the refusal is recorded
   * (FR-008, FR-010). Reached only by a concurrent change, so the count is made to say so.
   */
  @Test
  @DisplayName("letzter handlungsfähiger Administrator → 409 LAST_ADMINISTRATOR mit ACCESS_DENIED")
  void refusesLastAdministrator() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String other = activeAccount(passkey);
    provisioning.grantRole(other, AccountRole.ADMINISTRATOR);
    UUID otherId = account(other).get("_id", UUID.class);
    admin.reauthenticate();
    doReturn(1L).when(roleChangesSpy).activeAdministrators();
    long deniedBefore = events("ACCESS_DENIED");

    MvcResult result = createCode(otherId.toString());

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(result)).isEqualTo("LAST_ADMINISTRATOR");
    assertThat(events("ACCESS_DENIED") - deniedBefore).isEqualTo(1);
    assertThat(account(other).getString("status")).isEqualTo("ACTIVE");
    assertThat(resetCodes(otherId)).isEmpty();
  }

  /**
   * At most 20 open reset codes; replacing, revoking and expiry free a place (FR-010,
   * data-model.md: invitation_counter {@code open_resets}).
   */
  @Test
  @DisplayName("21. offener Code → 409; Ersetzen, Widerruf und Ablauf geben Platz frei")
  void limitsOpenCodes() throws Exception {
    Person first = person();
    Person second = person();
    resetCode(first);
    List<UUID> others = openResetCodes(19);

    MvcResult tooMany = createCode(second.id());
    assertThat(tooMany.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(tooMany)).isEqualTo("TOO_MANY_OPEN_RESET_CODES");
    assertThat(account(second.username()).getString("status")).isEqualTo("ACTIVE");

    assertThat(createCode(first.id()).getResponse().getStatus()).isEqualTo(201);

    mongo
        .getCollection("invitations")
        .updateOne(
            new Document("_id", others.getFirst()),
            new Document("$set", new Document("expiresAt", Date.from(clock.instant()))));
    assertThat(createCode(second.id()).getResponse().getStatus()).isEqualTo(201);
    assertThat(createCode(UUID.randomUUID().toString()).getResponse().getStatus()).isEqualTo(404);

    assertThat(revokeCode(second.id()).getResponse().getStatus()).isEqualTo(200);
    Person third = person();
    assertThat(createCode(third.id()).getResponse().getStatus()).isEqualTo(201);
  }

  /** The eleventh code of a day is refused and recorded (FR-015). */
  @Test
  @DisplayName("11. Code am Tag → 429 USAGE_LIMIT_EXCEEDED")
  void limitsCodesPerDay() throws Exception {
    Person person = person();
    admin.reauthenticate();
    for (int i = 0; i < 10; i++) {
      limiter.consume(UserId.of(adminId()), UsageKind.RESET_CODE_CREATE);
    }
    long exceededBefore = events("USAGE_LIMIT_EXCEEDED");

    MvcResult result = createCode(person.id());

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(code(result)).isEqualTo("USAGE_LIMIT_EXCEEDED");
    assertThat(events("USAGE_LIMIT_EXCEEDED") - exceededBefore).isEqualTo(1);
    assertThat(account(person.username()).getString("status")).isEqualTo("ACTIVE");
  }

  /**
   * Revoking an open code makes the account active again with its old factors; provisional data is
   * removed (FR-010).
   */
  @Test
  @DisplayName("Widerruf eines offenen Codes → ACTIVE, vorläufige Angaben entfernt")
  void revokesOpenCode() throws Exception {
    Person person = person();
    String value = resetCode(person);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(redeemReset(browser, person.username(), value).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(resetPassword(browser, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(200);
    assertThat(passkeys(person.username())).hasSize(2);

    MvcResult revoked = revokeCode(person.id());

    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(revoked).path("status").asString()).isEqualTo("ACTIVE");
    Document account = account(person.username());
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.containsKey("reset")).isFalse();
    assertThat(passkeys(person.username())).hasSize(1);
    Document stored = storedCode(value);
    assertThat(stored.getString("status")).isEqualTo("REVOKED");
    assertThat(stored.get("revokedBy")).isEqualTo(adminId());
    assertThat(eventsOf("RESET_CODE_REVOKED")).hasSize(1);
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    LoginBrowser again = new LoginBrowser(mvc);
    again.login(person.username(), de.vera.next.support.IdentityTestSupport.OWN_PASSWORD);
    assertThat(again.loginWithPasskey(person.passkey(), true, false)).isEqualTo(200);
    assertThat(again.step()).isEqualTo("AUTHENTICATED");
    assertThat(revokeCode(person.id()).getResponse().getStatus()).isEqualTo(409);
  }

  /**
   * After 24 hours the job marks the code expired, the account keeps waiting; the revocation of an
   * expired code makes a locked account active again and keeps it locked (FR-010, FR-016).
   */
  @Test
  @DisplayName("Ablauf nach 24 h: EXPIRED, Konto bleibt RESET_PENDING; Widerruf danach")
  void expiresAndRevokesExpired() throws Exception {
    Person person = person();
    String value = resetCode(person);
    clock.advance(Duration.ofHours(24).minusSeconds(1));
    job.run();
    assertThat(storedCode(value).getString("status")).isEqualTo("OPEN");

    clock.advance(Duration.ofSeconds(1));
    job.run();
    job.run();

    Document stored = storedCode(value);
    assertThat(stored.getString("status")).isEqualTo("EXPIRED");
    assertThat(stored.getDate("retainUntil").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofDays(730)));
    assertThat(account(person.username()).getString("status")).isEqualTo("RESET_PENDING");
    List<Document> expired = eventsOf("RESET_CODE_EXPIRED");
    assertThat(expired).hasSize(1);
    assertThat(expired.getFirst().getList("subjectIds", String.class))
        .containsExactly(person.id(), stored.get("_id").toString());
    assertThat(expired.getFirst().get("details", Document.class)).containsEntry("actor", "SYSTEM");

    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", person.uuid()),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(clock.instant()))
                        .append("lockedBy", adminId().toString())
                        .append("note", "Verdacht"))));
    // The session of the first administrator ended with the 24 hours.
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    MvcResult revoked = revokeCode(person.id());

    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    Document account = account(person.username());
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.containsKey("lock")).isTrue();
    assertThat(storedCode(value).getString("status")).isEqualTo("EXPIRED");
    assertThat(eventsOf("RESET_CODE_REVOKED").getFirst().getList("subjectIds", String.class))
        .containsExactly(person.id(), stored.get("_id").toString());
  }

  /** Without its event the expiry does not happen; the next run catches up (FR-016). */
  @Test
  @DisplayName("Ereignis des Ablaufs nicht speicherbar → nächster Lauf holt nach")
  void expiryWaitsForEvent() throws Exception {
    Person person = person();
    String value = resetCode(person);
    clock.advance(Duration.ofHours(24));

    refusingEvents("RESET_CODE_EXPIRED", job::run);

    assertThat(storedCode(value).getString("status")).isEqualTo("OPEN");
    job.run();
    assertThat(storedCode(value).getString("status")).isEqualTo("EXPIRED");
    assertThat(eventsOf("RESET_CODE_EXPIRED")).hasSize(1);
  }

  /** A creation that cannot be recorded does not happen (FR-016). */
  @Test
  @DisplayName("Ereignis nicht speicherbar → kein Code, keine Änderung")
  void noCodeWithoutEvent() throws Exception {
    Person person = person();
    admin.reauthenticate();

    refusingEvents(
        "RESET_CODE_CREATED",
        () -> assertThat(createCode(person.id()).getResponse().getStatus()).isEqualTo(503));

    assertThat(account(person.username()).getString("status")).isEqualTo("ACTIVE");
    assertThat(resetCodes(person.uuid())).isEmpty();
    assertThat(person.browser().step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * Inserts open reset codes of unknown accounts.
   *
   * @param number how many
   * @return their IDs
   */
  private List<UUID> openResetCodes(int number) {
    List<UUID> ids = new java.util.ArrayList<>();
    for (int i = 0; i < number; i++) {
      UUID id = UUID.randomUUID();
      byte[] hash = new byte[32];
      new java.security.SecureRandom().nextBytes(hash);
      mongo
          .getCollection("invitations")
          .insertOne(
              new Document("_id", id)
                  .append("kind", "RESET")
                  .append("status", "OPEN")
                  .append("accountId", UUID.randomUUID())
                  .append("codeHash", new Binary(hash))
                  .append("createdAt", Date.from(clock.instant()))
                  .append("expiresAt", Date.from(clock.instant().plus(Duration.ofHours(24)))));
      ids.add(id);
    }
    return ids;
  }
}
