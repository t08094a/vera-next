package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** Account creation with an invitation code (002 tasks.md T005, T029; US2; FR-008 to FR-013). */
class RegistrationIT extends RegistrationIntegrationTest {

  /**
   * Spike of research R4: a passkey can be registered for a provisional record; record and passkey
   * carry the expiry that the TTL indexes use (002 tasks.md T005).
   */
  @Test
  @DisplayName("Spike: Passkey für vorläufiges Konto, beide mit Ablauf für den TTL-Index")
  void passkeyForProvisionalRecord() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    assertThat(password(browser, PASSWORD).getResponse().getStatus()).isEqualTo(200);
    String username = browser.state().path("username").asString();

    assertThat(browser.step()).isEqualTo("REGISTRATION_PASSKEY");
    assertThat(account(username).getString("status")).isEqualTo("REGISTERING");
    assertThat(account(username).getDate("registrationExpiresAt").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofMinutes(15)));
    assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(200);
    Document passkey = mongo.getCollection("passkeys").find().first();
    assertThat(passkey).isNotNull();
    assertThat(passkey.getDate("pendingUntil")).isNotNull();
  }

  /** The whole creation ends in a pending account; the code is used (US2-1). */
  @Test
  @DisplayName("Kontoanlage mit gültigem Code endet in „Freigabe ausstehend“")
  void createsPendingAccount() throws Exception {
    String code = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String sessionBefore = String.valueOf(browser.sessionCookie());

    MvcResult redeemed = redeem(browser, code.toLowerCase(java.util.Locale.ROOT).replace("-", " "));

    assertThat(redeemed.getResponse().getStatus()).isEqualTo(200);
    JsonNode state = json(redeemed);
    assertThat(state.path("step").asString()).isEqualTo("REGISTRATION_PASSWORD");
    String username = state.path("username").asString();
    assertThat(username).matches("vp-[a-km-np-z2-9]{8}");
    assertThat(state.path("registrationExpiresAt").asString()).isEqualTo("2030-01-01T10:00:00Z");
    assertThat(String.valueOf(browser.sessionCookie())).isNotEqualTo(sessionBefore);
    assertThat(storedCode(code).getString("status")).isEqualTo("OPEN");
    assertThat(mongo.getCollection("accounts").countDocuments()).isZero();

    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertThat(browser.createRecoveryCodes()).hasSize(10);
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(200);

    assertThat(browser.step()).isEqualTo("AWAITING_APPROVAL");
    Document account = account(username);
    assertThat(account.getString("status")).isEqualTo("PENDING_APPROVAL");
    assertThat(account.getList("roles", String.class)).containsExactly("TRUSTED_PERSON");
    assertThat(account.getDate("registeredAt").toInstant()).isEqualTo(clock.instant());
    assertThat(account.containsKey("registrationExpiresAt")).isFalse();
    assertThat(account.get("invitationId")).isEqualTo(storedCode(code).get("_id"));
    assertThat(storedCode(code).getString("status")).isEqualTo("USED");
    Document passkey = mongo.getCollection("passkeys").find().first();
    assertThat(passkey).isNotNull();
    assertThat(passkey.containsKey("pendingUntil")).isFalse();
    assertThat(events("ACCOUNT_REGISTERED")).isEqualTo(1);
    assertThat(browser.send(post("/api/mandates")).getResponse().getStatus()).isEqualTo(403);
  }

  /** Wrong, expired, revoked and used codes get the same neutral answer (US2-2, FR-009). */
  @Test
  @DisplayName("falscher, abgelaufener, widerrufener und benutzter Code: neutrale Antwort")
  void rejectsInvalidCodesNeutrally() throws Exception {
    String expired = openCode(InvitationKind.INVITATION);
    clock.advance(Duration.ofDays(8));
    String revoked = openCode(InvitationKind.INVITATION);
    // The later codes are created now and stay valid for the 80 minutes of the loop.
    invitations.revoke(
        storedCode(revoked).get("_id", UUID.class),
        de.vera.next.shared.UserId.random(),
        clock.instant());
    String used = openCode(InvitationKind.INVITATION);
    invitations.markUsed(
        storedCode(used).get("_id", UUID.class),
        de.vera.next.shared.UserId.random(),
        clock.instant());

    for (String code : List.of("AAAA-AAAA-AAAA", expired, revoked, used, "kein code")) {
      // Browsers without cookie share one waiting time (FR-010); it ends after 15 minutes.
      clock.advance(Duration.ofMinutes(16));
      LoginBrowser browser = new LoginBrowser(mvc);
      browser.state();
      MvcResult result = redeem(browser, code);
      assertThat(result.getResponse().getStatus()).as(code).isEqualTo(400);
      assertThat(json(result).path("code").asString()).isEqualTo("INVITATION_REJECTED");
      assertThat(browser.step()).isEqualTo("ANONYMOUS");
    }
    assertThat(mongo.getCollection("accounts").countDocuments()).isZero();
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "INVITATION_CODE_REJECTED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.containsKey("userId")).isFalse();
    assertThat(event.getDate("expiresAt").toInstant())
        .isEqualTo(event.getDate("occurredAt").toInstant().plus(Duration.ofDays(31)));
  }

  /** The provisional record cannot log in with its password. */
  @Test
  @DisplayName("vorläufiges Konto kann sich nicht anmelden")
  void provisionalRecordCannotLogIn() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String username =
        json(redeem(browser, openCode(InvitationKind.INVITATION))).path("username").asString();
    password(browser, PASSWORD);

    LoginBrowser other = new LoginBrowser(mvc);
    assertThat(other.login(username, PASSWORD)).isEqualTo(401);
  }

  /** Role, status and user name cannot be given (FR-011, FR-013). */
  @Test
  @DisplayName("Rolle, Status und Benutzerkennung sind nicht vorgebbar")
  void refusesManipulatedFields() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    long rejected = events("INPUT_REJECTED");

    MvcResult result =
        browser.sendJson(
            post("/api/registration/password"),
            "{\"newPassword\":\"" + PASSWORD + "\",\"roles\":[\"ADMINISTRATOR\"]}");

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(events("INPUT_REJECTED")).isEqualTo(rejected + 1);
    assertThat(mongo.getCollection("accounts").countDocuments()).isZero();
  }

  /** A rejected password is answered like in the initial setup (FR-011). */
  @Test
  @DisplayName("unzulässiges Passwort: 422, kein vorläufiges Konto")
  void refusesWeakPassword() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));

    MvcResult result = password(browser, "zu kurz");

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(mongo.getCollection("accounts").countDocuments()).isZero();
    assertThat(browser.step()).isEqualTo("REGISTRATION_PASSWORD");
  }

  /**
   * 15 minutes without request end the account creation; requests move the end, up to 60 minutes
   * after redeeming (FR-012).
   */
  @Test
  @DisplayName("Inaktivität von 15 Minuten und Frist von 60 Minuten beenden die Kontoanlage")
  void endsAfterInactivityAndDeadline() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String username =
        json(redeem(browser, openCode(InvitationKind.INVITATION))).path("username").asString();
    password(browser, PASSWORD);
    clock.advance(Duration.ofMinutes(10));
    assertThat(browser.step()).isEqualTo("REGISTRATION_PASSKEY");
    assertThat(account(username).getDate("registrationExpiresAt").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofMinutes(15)));

    clock.advance(Duration.ofMinutes(16));

    assertThat(browser.step()).isEqualTo("ANONYMOUS");

    LoginBrowser late = new LoginBrowser(mvc);
    late.state();
    redeem(late, openCode(InvitationKind.INVITATION));
    password(late, PASSWORD);
    for (int i = 0; i < 6; i++) {
      clock.advance(Duration.ofMinutes(10));
      late.step();
    }
    assertThat(late.step()).isEqualTo("ANONYMOUS");
  }

  /** A code that becomes invalid meanwhile stops the completion neutrally (Edge Case, FR-009). */
  @Test
  @DisplayName("zwischenzeitlich widerrufener Code: Abschluss abgewiesen, kein Konto")
  void refusesCompletionWithRevokedCode() throws Exception {
    String code = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String username = json(redeem(browser, code)).path("username").asString();
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    invitations.revoke(
        storedCode(code).get("_id", UUID.class),
        de.vera.next.shared.UserId.random(),
        clock.instant());

    MvcResult result = browser.send(post("/api/auth/recovery-codes/acknowledge"));

    assertThat(result.getResponse().getStatus()).isEqualTo(410);
    assertThat(json(result).path("code").asString()).isEqualTo("REGISTRATION_EXPIRED");
    assertThat(account(username).getString("status")).isEqualTo("REGISTERING");
    assertThat(browser.step()).isEqualTo("ANONYMOUS");
  }

  /** Aborting removes the provisional data at once; the code stays valid (US2-5). */
  @Test
  @DisplayName("Abbruch entfernt vorläufige Angaben, Code bleibt gültig")
  void abortKeepsCode() throws Exception {
    String code = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String username = json(redeem(browser, code)).path("username").asString();
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));

    assertThat(browser.send(delete("/api/registration")).getResponse().getStatus()).isEqualTo(204);

    assertThat(browser.step()).isEqualTo("ANONYMOUS");
    assertThat(mongo.getCollection("passkeys").countDocuments()).isZero();
    Document account = account(username);
    assertThat(account.containsKey("passwordHash")).isFalse();
    assertThat(account.getDate("registrationExpiresAt"))
        .isBeforeOrEqualTo(Date.from(clock.instant()));
    assertThat(storedCode(code).getString("status")).isEqualTo("OPEN");
    LoginBrowser again = new LoginBrowser(mvc);
    again.state();
    assertThat(redeem(again, code).getResponse().getStatus()).isEqualTo(200);
  }

  /** The account creation is not completed without a passkey (review of PR #3). */
  @Test
  @DisplayName("Abschluss ohne Passkey wird abgewiesen")
  void refusesCompletionWithoutPasskey() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    redeem(browser, openCode(InvitationKind.INVITATION));
    password(browser, PASSWORD);
    browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    browser.createRecoveryCodes();
    mongo.getCollection("passkeys").deleteMany(new org.bson.Document());

    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(410);
  }
}
