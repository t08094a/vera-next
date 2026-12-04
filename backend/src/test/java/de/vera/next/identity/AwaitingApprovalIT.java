package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.support.LoginBrowser;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Accounts waiting for approval: no mandates, but the own access (002 tasks.md T057; US4; FR-014,
 * FR-028; SC-003).
 */
class AwaitingApprovalIT extends RegistrationIntegrationTest {

  /** A new login of a pending account ends in the step of the hint (US4-1). */
  @Test
  @DisplayName("Anmeldung eines wartenden Kontos endet im Schritt „Freigabe ausstehend“")
  void logsInToAwaitingApproval() throws Exception {
    Pending pending = pendingAccount();
    LoginBrowser browser = new LoginBrowser(mvc);

    assertThat(browser.login(pending.username(), PASSWORD)).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
    assertThat(browser.loginWithPasskey(pending.passkey(), true, false)).isEqualTo(200);

    assertThat(browser.step()).isEqualTo("AWAITING_APPROVAL");
    assertThat(browser.state().path("roles").get(0).asString()).isEqualTo("TRUSTED_PERSON");
  }

  /** Every mandate operation is refused and recorded (US4-2, SC-003). */
  @Test
  @DisplayName("jede Mandatsoperation wird abgewiesen und protokolliert")
  void refusesMandates() throws Exception {
    Pending pending = pendingAccount();
    long denied = events("ACCESS_DENIED");
    List<MvcResult> results =
        List.of(
            pending.browser().send(get("/api/mandates")),
            pending.browser().send(get("/api/mandates/AAAAAAAAAAAAAAAAAAAAAA")),
            pending.browser().sendJson(post("/api/mandates"), "{}"),
            pending.browser().sendJson(put("/api/mandates/AAAAAAAAAAAAAAAAAAAAAA"), "{}"));

    for (MvcResult result : results) {
      assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }
    assertThat(events("ACCESS_DENIED") - denied).isEqualTo(results.size());
    assertThat(mongo.getCollection("mandates").countDocuments()).isZero();
  }

  /** The own access can be managed after a renewed login (FR-014). */
  @Test
  @DisplayName("Zugang verwalten nach erneuter Anmeldung")
  void managesOwnAccess() throws Exception {
    Pending pending = pendingAccount();
    LoginBrowser browser = pending.browser();

    assertThat(browser.send(get("/api/account/sessions")).getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.send(post("/api/account/recovery-codes")).getResponse().getStatus())
        .isEqualTo(403);
    browser.reauthenticate(PASSWORD, pending.passkey());
    assertThat(browser.send(post("/api/account/recovery-codes")).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(
            browser
                .sendJson(
                    put("/api/account/password"),
                    "{\"currentPassword\":\""
                        + PASSWORD
                        + "\",\"newPassword\":\"ein ganz neues langes Passwort für später\"}")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat(browser.step()).isEqualTo("AWAITING_APPROVAL");
    assertThat(
            new LoginBrowser(mvc)
                .login(pending.username(), "ein ganz neues langes Passwort für später"))
        .isEqualTo(200);
  }
}
