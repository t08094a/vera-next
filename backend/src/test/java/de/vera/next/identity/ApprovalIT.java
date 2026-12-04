package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Approval and rejection of pending accounts (002 tasks.md T049; US3; FR-004, FR-015 to FR-020;
 * data-model.md: accounts.rejectedAt, accounts.rejectedBy, accounts.purgeAt).
 */
class ApprovalIT extends RegistrationIntegrationTest {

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

  /** The list names user name, creation, deadline and note, no access data (US3-1). */
  @Test
  @DisplayName("Liste ausstehender Konten ohne Zugangsdaten")
  void listsPendingAccounts() throws Exception {
    Pending pending = pendingAccount();

    JsonNode list = json(admin.browser().send(get("/api/admin/pending-accounts")));

    assertThat(list.size()).isEqualTo(1);
    JsonNode entry = list.get(0);
    assertThat(entry.path("username").asString()).isEqualTo(pending.username());
    assertThat(entry.path("id").asString()).isEqualTo(pending.id());
    assertThat(entry.path("invitationNote").asString()).isEqualTo("Bezirk Nord");
    assertThat(entry.path("decisionDeadline").asString()).isEqualTo("2030-01-31T09:00:00Z");
    assertThat(entry.toString()).doesNotContain("passwordHash").doesNotContain("recoveryCodes");
  }

  /** Approval needs a renewed login and takes effect with the next request (US3-2, SC-004). */
  @Test
  @DisplayName("Freischalten nach erneuter Anmeldung, wirkt mit der nächsten Anfrage")
  void approves() throws Exception {
    Pending pending = pendingAccount();
    assertThat(approve(pending).getResponse().getStatus()).isEqualTo(403);

    admin.reauthenticate();
    MvcResult approved = approve(pending);

    assertThat(approved.getResponse().getStatus()).isEqualTo(204);
    assertThat(pending.browser().step()).isEqualTo("AUTHENTICATED");
    assertThat(pending.browser().send(get("/api/mandates")).getResponse().getStatus())
        .isEqualTo(200);
    Document account = account(pending.username());
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.getList("roles", String.class)).containsExactly("TRUSTED_PERSON");
    assertThat(account.getDate("approvedAt")).isNotNull();
    assertThat(events("ACCOUNT_APPROVED")).isEqualTo(1);
    Document code = mongo.getCollection("invitations").find().first();
    assertThat(code).isNotNull();
    assertThat(code.containsKey("note")).isFalse();
    assertThat(approve(pending).getResponse().getStatus()).isEqualTo(409);
  }

  /** Rejection removes the access data and ends the sessions (US3-3, FR-017). */
  @Test
  @DisplayName("Ablehnen entfernt Zugangsdaten und beendet Sitzungen")
  void rejects() throws Exception {
    Pending pending = pendingAccount();

    MvcResult rejected = admin.browser().send(post(path(pending, "rejection")));

    assertThat(rejected.getResponse().getStatus()).isEqualTo(204);
    assertThat(pending.browser().step()).isEqualTo("ANONYMOUS");
    Document account = account(pending.username());
    assertThat(account.getString("status")).isEqualTo("REJECTED");
    assertThat(account.containsKey("passwordHash")).isFalse();
    assertThat(account.containsKey("recoveryCodes")).isFalse();
    assertThat(account.getDate("purgeAt").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofDays(31)));
    assertThat(mongo.getCollection("passkeys").countDocuments(new Document())).isEqualTo(1);
    assertThat(new LoginBrowser(mvc).login(pending.username(), PASSWORD)).isEqualTo(401);
    assertThat(events("ACCOUNT_REJECTED")).isEqualTo(1);
    assertThat(admin.browser().send(post(path(pending, "rejection"))).getResponse().getStatus())
        .isEqualTo(409);
  }

  /** Unknown accounts and approved accounts cannot be decided (US3-4, FR-019). */
  @Test
  @DisplayName("unbekannte oder bereits entschiedene Konten: keine Entscheidung")
  void refusesUnknownAndDecided() throws Exception {
    admin.reauthenticate();
    assertThat(
            admin
                .browser()
                .send(
                    post(
                        "/api/admin/pending-accounts/6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11/approval"))
                .getResponse()
                .getStatus())
        .isEqualTo(404);
    String adminId = account(admin.username()).get("_id").toString();
    assertThat(
            admin
                .browser()
                .send(post("/api/admin/pending-accounts/" + adminId + "/rejection"))
                .getResponse()
                .getStatus())
        .isEqualTo(409);
    assertThat(account(admin.username()).getString("status")).isEqualTo("ACTIVE");
  }

  /** A trusted person cannot decide (US3-5). */
  @Test
  @DisplayName("Vertrauensperson kann nicht entscheiden")
  void trustedPersonDenied() throws Exception {
    Pending pending = pendingAccount();
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);

    assertThat(browser.send(post(path(pending, "rejection"))).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(account(pending.username()).getString("status")).isEqualTo("PENDING_APPROVAL");
  }

  /**
   * Sends {@code approveAccount}.
   *
   * @param pending the account
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult approve(Pending pending) throws Exception {
    return admin.browser().send(post(path(pending, "approval")));
  }

  /**
   * The path of a decision.
   *
   * @param pending the account
   * @param decision {@code approval} or {@code rejection}
   * @return the path
   */
  private static String path(Pending pending, String decision) {
    return "/api/admin/pending-accounts/" + pending.id() + "/" + decision;
  }
}
