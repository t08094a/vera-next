package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.ResetSessionSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Spike of the passkey registration during a reset (003 tasks.md T004, research R6, plan T-K8).
 *
 * <p>Risk: the registration of Spring Security resolves the user entity by user name or handle; an
 * account waiting for a reset with only the factor of the reset code, whose old passkeys with the
 * same {@code webAuthnUserHandle} still exist, might not be able to register a new passkey. The
 * spike shows that the registration works with the existing handle, so the fallback of plan.md (a
 * new handle at completion) is not needed. That new passkeys get {@code pendingUntil} and are never
 * accepted for a login follows with T047 ({@code ResetIT.pendingFactorsUnusable}).
 */
class ResetPasskeySpikeIT extends IdentityIntegrationTest {

  @Autowired private AccountRepository accounts;

  @Autowired private MongoIndexedSessionRepository sessions;

  /**
   * A new passkey is registered beside the old one for the same handle; the old one stays unchanged
   * and still logs in once the account is active again.
   */
  @Test
  @DisplayName("neuer Passkey im Schritt RESET_PASSKEY neben dem alten, alter bleibt gültig")
  void registersBesideOldPasskey() throws Exception {
    SoftwarePasskey old = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(old);
    Account active = accounts.findByUsername(username);
    assertThat(active).isNotNull();
    Binary handle = new Binary(active.webAuthnUserHandle());
    Document oldPasskey = passkeys(handle).get(0);
    Instant deadline = clock.instant().plus(Duration.ofMinutes(60));
    setAccount(
        username,
        new Document(
            "$set",
            new Document("status", "RESET_PENDING")
                .append(
                    "reset",
                    new Document("pendingPasswordHash", "x")
                        .append("expiresAt", Date.from(deadline)))));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    ResetSessionSupport.resetPasskey(
        sessions,
        browser,
        accounts.findByUsername(username),
        UUID.randomUUID(),
        deadline,
        clock.instant());
    assertThat(browser.step()).isEqualTo("RESET_PASSKEY");
    long addedBefore = events("PASSKEY_ADDED");

    assertThat(browser.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN))).isEqualTo(200);

    List<Document> stored = passkeys(handle);
    assertThat(stored).hasSize(2);
    assertThat(stored).contains(oldPasskey);
    assertThat(events("PASSKEY_ADDED") - addedBefore).isEqualTo(1);
    assertThat(account(username).getString("status")).isEqualTo("RESET_PENDING");

    setAccount(
        username,
        new Document("$set", new Document("status", "ACTIVE"))
            .append("$unset", new Document("reset", "")));
    LoginBrowser login = new LoginBrowser(mvc);
    assertThat(login.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(login.loginWithPasskey(old, true, false)).isEqualTo(200);
    assertThat(login.step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * Reads the passkeys of a handle.
   *
   * @param handle the WebAuthn user handle
   * @return the stored documents
   */
  private List<Document> passkeys(Binary handle) {
    return mongo
        .getCollection("passkeys")
        .find(new Document("userHandle", handle))
        .into(new java.util.ArrayList<>());
  }

  /**
   * Changes an account directly.
   *
   * @param username the user name
   * @param update the update
   */
  private void setAccount(String username, Document update) {
    mongo.getCollection("accounts").updateOne(new Document("username", username), update);
  }
}
