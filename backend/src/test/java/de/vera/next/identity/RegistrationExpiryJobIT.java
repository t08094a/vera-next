package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.registration.RegistrationExpiryJob;
import java.time.Duration;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Expiry of codes, automatic rejection and purge of rejected accounts (002 tasks.md T050; FR-004,
 * FR-005, FR-017, FR-018, FR-021; data-model.md: accounts.purgeAt, invitations.retainUntil).
 */
class RegistrationExpiryJobIT extends RegistrationIntegrationTest {

  @Autowired private RegistrationExpiryJob job;

  /** Codes past their validity become expired, once, with their note removed. */
  @Test
  @DisplayName("abgelaufene Codes werden EXPIRED, Vermerk entfernt, einmal protokolliert")
  void expiresCodes() {
    String code = openCode(InvitationKind.INVITATION);
    clock.advance(Duration.ofDays(7));

    job.run();
    job.run();

    Document stored = storedCode(code);
    assertThat(stored.getString("status")).isEqualTo("EXPIRED");
    assertThat(stored.containsKey("note")).isFalse();
    assertThat(stored.getDate("retainUntil").toInstant())
        .isEqualTo(clock.instant().plus(Duration.ofDays(730)));
    assertThat(events("INVITATION_EXPIRED")).isEqualTo(1);
  }

  /** 30 days without approval reject the account automatically (FR-018). */
  @Test
  @DisplayName("nach 30 Tagen ohne Freigabe automatisch abgelehnt")
  void rejectsAfterThirtyDays() throws Exception {
    Pending pending = pendingAccount();
    clock.advance(Duration.ofDays(30).minusMinutes(1));
    job.run();
    assertThat(account(pending.username()).getString("status")).isEqualTo("PENDING_APPROVAL");

    clock.advance(Duration.ofMinutes(1));
    job.run();

    Document account = account(pending.username());
    assertThat(account.getString("status")).isEqualTo("REJECTED");
    assertThat(account.getString("rejectedBy")).isEqualTo("SYSTEM");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ACCOUNT_REJECTED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class)).containsEntry("actor", "SYSTEM");
  }

  /** One month after the rejection only the blocked user name remains (FR-017). */
  @Test
  @DisplayName("ein Monat nach Ablehnung bleibt nur die gesperrte Benutzerkennung")
  void purgesRejectedAccounts() throws Exception {
    Pending pending = pendingAccount();
    clock.advance(Duration.ofDays(30));
    job.run();
    clock.advance(Duration.ofDays(31));

    job.run();

    Document account = account(pending.username());
    assertThat(account.keySet())
        .containsExactlyInAnyOrder("_id", "username", "status", "webAuthnUserHandle");
  }
}
