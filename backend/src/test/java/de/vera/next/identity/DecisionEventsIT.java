package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.mongodb.MongoException;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.registration.ApprovalService;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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

  @Autowired private ApprovalService approvals;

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
    doReturn(RoleChanges.Result.LAST_ADMINISTRATOR).when(roleChangesSpy).set(any(), any(), any());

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
    MongoException transientError = new MongoException("write conflict");
    transientError.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
    doThrow(new UncategorizedMongoDbException("write conflict", transientError))
        .doCallRealMethod()
        .when(roleChangesSpy)
        .lockAdministrators();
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
