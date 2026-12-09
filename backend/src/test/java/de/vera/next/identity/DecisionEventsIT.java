package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.mongodb.MongoException;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.PasswordHashing;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.identity.internal.registration.ApprovalService;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.UncategorizedMongoDbException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Security events only for changes that took effect, and retries of conflicting transactions (002
 * FR-021, FR-027; code review of 2026-12-04, findings 2 to 4). A competing decision is simulated by
 * letting the conditional change find nothing.
 */
class DecisionEventsIT extends RegistrationIntegrationTest {

  @MockitoSpyBean private AccountRepository accountsSpy;

  @MockitoSpyBean private RoleChanges roleChangesSpy;

  @MockitoSpyBean private SecurityEvents eventsSpy;

  @MockitoSpyBean private InvitationRepository invitationsSpy;

  @MockitoSpyBean private UsageLimiter limiterSpy;

  @MockitoSpyBean private PasswordHashing hashingSpy;

  @Autowired private ApprovalService approvals;

  @Autowired private SetupCodes setupCodes;

  /**
   * Builds a write conflict of MongoDB that may be retried.
   *
   * @return the conflict
   */
  private static UncategorizedMongoDbException conflict() {
    MongoException transientError = new MongoException("write conflict");
    transientError.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
    return new UncategorizedMongoDbException("write conflict", transientError);
  }

  /**
   * A role change whose first attempt fails after its event was written is retried; the event of
   * the failed attempt is rolled back with it, so there is exactly one (second code review of
   * 2026-12-04, finding 1).
   */
  @Test
  @DisplayName("Rollenereignis nach wiederholtem Konflikt genau einmal")
  void roleEventOnceAfterRetriedConflict() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String username = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String id = account(username).get("_id").toString();
    admin.reauthenticate();
    long granted = events("ROLE_GRANTED");
    doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw conflict();
            })
        .doCallRealMethod()
        .when(eventsSpy)
        .requireInTransaction(any(), any(), anyList(), anyMap(), any(), any());

    MvcResult result =
        admin
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + id + "/roles"),
                "{\"roles\":[\"TRUSTED_PERSON\",\"ADMINISTRATOR\"]}");

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
    assertThat(events("ROLE_GRANTED") - granted).isEqualTo(1);
  }

  /** An approval whose transaction fails after the event leaves neither event nor change. */
  @Test
  @DisplayName("gescheiterte Freigabe: weder Ereignis noch Änderung")
  void failedApprovalLeavesNoEvent() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Pending pending = pendingAccount();
    admin.reauthenticate();
    doAnswer(
            invocation -> {
              invocation.callRealMethod();
              throw new IllegalStateException("commit failed");
            })
        .when(eventsSpy)
        .requireInTransaction(any(), any(), anyList(), anyMap(), any(), any());

    admin.browser().send(post("/api/admin/pending-accounts/" + pending.id() + "/approval"));

    assertThat(events("ACCOUNT_APPROVED")).isZero();
    assertThat(account(pending.username()).getString("status")).isEqualTo("PENDING_APPROVAL");
  }

  /** A write conflict of an approval is retried (finding 2). */
  @Test
  @DisplayName("Schreibkonflikt bei der Freigabe wird wiederholt")
  void retriesApprovalOnConflict() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Pending pending = pendingAccount();
    admin.reauthenticate();
    doThrow(conflict()).doCallRealMethod().when(accountsSpy).approve(any(), any(), any());

    MvcResult result =
        admin.browser().send(post("/api/admin/pending-accounts/" + pending.id() + "/approval"));

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
    assertThat(account(pending.username()).getString("status")).isEqualTo("ACTIVE");
  }

  /** One failing automatic rejection does not stop the others (finding 2). */
  @Test
  @DisplayName("automatische Ablehnung läuft nach einem Fehler weiter")
  void rejectOverdueContinuesAfterFailure() throws Exception {
    pendingAccount();
    pendingAccount();
    clock.advance(Duration.ofDays(30));
    doThrow(new IllegalStateException("broken"))
        .doCallRealMethod()
        .when(accountsSpy)
        .reject(any(), any(), any(), any());

    assertThat(approvals.rejectOverdue()).isEqualTo(1);
  }

  /** A code that was not stored records no creation (finding 4). */
  @Test
  @DisplayName("nicht gespeicherter Code: kein Ereignis INVITATION_CREATED")
  void noCreatedEventWithoutCode() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    long created = events("INVITATION_CREATED");
    doReturn(false).when(invitationsSpy).createIfFewerThan(any(), any(), anyInt(), any());

    MvcResult result =
        admin.browser().sendJson(post("/api/admin/invitations"), "{\"note\":\"Bezirk\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(events("INVITATION_CREATED")).isEqualTo(created);
  }

  /**
   * Two creations at the daily limit: the refused one stores no code (finding 3). The race is
   * simulated by letting the read-only check pass.
   */
  @Test
  @DisplayName("Tageslimit: abgewiesene Erzeugung speichert keinen Code")
  void refusedCreationStoresNoCode() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    for (int i = 0; i < 10; i++) {
      assertThat(
              admin
                  .browser()
                  .sendJson(post("/api/admin/invitations"), "{\"note\":\"Code " + i + "\"}")
                  .getResponse()
                  .getStatus())
          .isEqualTo(201);
    }
    doNothing().when(limiterSpy).requireAvailable(any(), any());
    long open = openInvitations();

    MvcResult result =
        admin.browser().sendJson(post("/api/admin/invitations"), "{\"note\":\"Code X\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(openInvitations()).isEqualTo(open);
  }

  /** A collision of the drawn user name draws a new one (finding 7). */
  @Test
  @DisplayName("Kollision der Benutzerkennung: neue Kennung statt Fehler 500")
  void drawsNewUsernameOnCollision() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    doThrow(new DuplicateKeyException("username"))
        .doCallRealMethod()
        .when(accountsSpy)
        .insert(any());

    MvcResult result = password(browser, PASSWORD);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("REGISTRATION_PASSKEY");
  }

  /**
   * A second acknowledgement that loses against a concurrent one does not end the session of the
   * account just created (review of PR #3). Simulated: the other request completes just before.
   */
  @Test
  @DisplayName("doppelte Bestätigung: Konto bleibt, Sitzung wird nicht beendet")
  void duplicateAcknowledgementKeepsSession() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    String username = browser.state().path("username").asString();
    // The concurrent request completes first: account pending, code used.
    doAnswer(
            invocation -> {
              mongo
                  .getCollection("accounts")
                  .updateOne(
                      new Document("username", username),
                      new Document("$set", new Document("status", "PENDING_APPROVAL")));
              mongo
                  .getCollection("invitations")
                  .updateMany(
                      new Document("status", "OPEN").append("kind", "INVITATION"),
                      new Document("$set", new Document("status", "USED")));
              return invocation.callRealMethod();
            })
        .when(invitationsSpy)
        .findById(any());

    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(409);
    assertThat(account(username).getString("status")).isEqualTo("PENDING_APPROVAL");
    assertThat(browser.step()).isNotEqualTo("ANONYMOUS");
  }

  /** A password change without effect records no change (review of PR #3). */
  @Test
  @DisplayName("Passwortwechsel ohne Wirkung: kein Ereignis PASSWORD_CHANGED")
  void noPasswordEventWithoutChange() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    long changed = events("PASSWORD_CHANGED");
    // The account is rejected while the new password is hashed, so the change finds no account.
    doAnswer(
            invocation -> {
              Object hash = invocation.callRealMethod();
              mongo
                  .getCollection("accounts")
                  .updateOne(
                      new Document("username", admin.username()),
                      new Document("$set", new Document("status", "REJECTED")));
              return hash;
            })
        .when(hashingSpy)
        .hash(any());

    MvcResult result =
        admin
            .browser()
            .sendJson(
                put("/api/account/password"),
                "{\"currentPassword\":\""
                    + IdentityTestSupport.OWN_PASSWORD
                    + "\",\"newPassword\":\"ein ganz anderes neues Passwort\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(events("PASSWORD_CHANGED")).isEqualTo(changed);
  }

  /** A setup code whose event cannot be written is not stored (review of PR #3). */
  @Test
  @DisplayName("Einrichtungscode ohne Ereignis wird nicht gespeichert")
  void noSetupCodeWithoutEvent() {
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.SETUP_CODE_CREATED, new RuntimeException("down")))
        .when(eventsSpy)
        .requireInTransaction(
            eq(SecurityEventType.SETUP_CODE_CREATED), any(), anyList(), anyMap(), any(), any());

    assertThatThrownBy(setupCodes::create).isInstanceOf(SecurityEventNotRecordedException.class);
    assertThat(
            mongo
                .getCollection("invitations")
                .countDocuments(new Document("kind", "SETUP").append("status", "OPEN")))
        .isZero();
  }

  /**
   * Counts the open invitation codes in the database.
   *
   * @return the number
   */
  private long openInvitations() {
    return mongo
        .getCollection("invitations")
        .countDocuments(new Document("status", "OPEN").append("kind", "INVITATION"));
  }

  /** An approval that loses against a concurrent decision records no approval. */
  @Test
  @DisplayName("Freigabe ohne Wirkung: kein Ereignis ACCOUNT_APPROVED")
  void noApprovalEventWithoutChange() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Pending pending = pendingAccount();
    admin.reauthenticate();
    doReturn(false).when(accountsSpy).approve(any(), any(), any());

    MvcResult result =
        admin.browser().send(post("/api/admin/pending-accounts/" + pending.id() + "/approval"));

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(events("ACCOUNT_APPROVED")).isZero();
  }

  /** The automatic rejection that loses against an approval records no rejection. */
  @Test
  @DisplayName("automatische Ablehnung ohne Wirkung: kein Ereignis ACCOUNT_REJECTED")
  void noRejectionEventWithoutChange() throws Exception {
    pendingAccount();
    clock.advance(Duration.ofDays(30));
    doReturn(false).when(accountsSpy).reject(any(), any(), any(), any());

    assertThat(approvals.rejectOverdue()).isZero();

    assertThat(events("ACCOUNT_REJECTED")).isZero();
  }

  /** A role change refused inside the transaction records no granted or taken role. */
  @Test
  @DisplayName("Rollenänderung ohne Wirkung: keine Ereignisse ROLE_GRANTED/ROLE_REVOKED")
  void noRoleEventWithoutChange() throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    String id = account(username).get("_id").toString();
    admin.reauthenticate();
    long granted = events("ROLE_GRANTED");
    doReturn(RoleChanges.Result.LAST_ADMINISTRATOR)
        .when(roleChangesSpy)
        .change(any(), any(), any());

    MvcResult result =
        admin
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + id + "/roles"),
                "{\"roles\":[\"TRUSTED_PERSON\",\"ADMINISTRATOR\"]}");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(events("ROLE_GRANTED")).isEqualTo(granted);
  }

  /** A completion whose code was used meanwhile records no account creation. */
  @Test
  @DisplayName("Abschluss ohne Wirkung: kein Ereignis ACCOUNT_REGISTERED")
  void noRegistrationEventWithoutChange() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    doReturn(false).when(accountsSpy).completeRegistration(any(), any(), any(), any(), any());

    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(410);
    assertThat(events("ACCOUNT_REGISTERED")).isZero();
  }

  /** A write conflict of the first setup is retried instead of failing (finding 4). */
  @Test
  @DisplayName("Schreibkonflikt bei der Ersteinrichtung wird wiederholt")
  void retriesFirstSetupOnConflict() throws Exception {
    doThrow(conflict()).doCallRealMethod().when(roleChangesSpy).lockAdministrators();
    String code = openCode(InvitationKind.SETUP);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, code);
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();

    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
  }
}
