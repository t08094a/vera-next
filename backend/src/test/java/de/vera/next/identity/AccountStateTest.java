package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * States of an account and whether they allow a login or a running session (002 tasks.md T009,
 * data-model.md: accounts.status, accounts.registrationExpiresAt, accounts.roles).
 */
class AccountStateTest {

  private static final Instant NOW = Instant.parse("2030-01-01T09:00:00Z");

  /** A pending account may log in, so it can see the hint and manage its access (FR-014). */
  @Test
  @DisplayName("Konto mit ausstehender Freigabe kann sich anmelden")
  void pendingApprovalCanLogIn() {
    Account account = account(AccountStatus.PENDING_APPROVAL, null);

    assertThat(account.canLogIn(NOW)).isTrue();
    assertThat(account.sessionValid(NOW)).isTrue();
  }

  /** A rejected account can neither log in nor keep a session (FR-017). */
  @Test
  @DisplayName("abgelehntes Konto: keine Anmeldung, keine Sitzung")
  void rejectedCannotLogIn() {
    Account account = account(AccountStatus.REJECTED, null);

    assertThat(account.canLogIn(NOW)).isFalse();
    assertThat(account.sessionValid(NOW)).isFalse();
  }

  /**
   * A provisional account never logs in with its password, but its registration session stays valid
   * until the deadline (FR-012, research R4).
   */
  @Test
  @DisplayName("vorläufiges Konto: keine Anmeldung, Sitzung der Kontoanlage bis zur Frist")
  void registeringOnlyInItsSessionUntilDeadline() {
    Account running = account(AccountStatus.REGISTERING, NOW.plus(Duration.ofMinutes(5)));
    Account expired = account(AccountStatus.REGISTERING, NOW);

    assertThat(running.canLogIn(NOW)).isFalse();
    assertThat(running.sessionValid(NOW)).isTrue();
    assertThat(expired.sessionValid(NOW)).isFalse();
  }

  /** Only an approved account carries its roles into the session (FR-014, FR-023). */
  @Test
  @DisplayName("nur freigeschaltete Konten erhalten ihre Rollen")
  void onlyActiveAccountsHaveEffectiveRoles() {
    assertThat(account(AccountStatus.ACTIVE, null).effectiveRoles())
        .containsExactlyInAnyOrder(AccountRole.TRUSTED_PERSON, AccountRole.ADMINISTRATOR);
    assertThat(account(AccountStatus.PENDING_APPROVAL, null).effectiveRoles()).isEmpty();
    assertThat(account(AccountStatus.REGISTERING, NOW.plusSeconds(60)).effectiveRoles()).isEmpty();
  }

  /**
   * Builds an account with both roles.
   *
   * @param status the status
   * @param registrationExpiresAt end of the registration, if any
   * @return the account
   */
  private static Account account(AccountStatus status, @Nullable Instant registrationExpiresAt) {
    return new Account(
        UserId.random(),
        "vp-abcdefgh",
        status,
        "hash",
        null,
        new byte[16],
        false,
        null,
        0,
        Set.of(AccountRole.TRUSTED_PERSON, AccountRole.ADMINISTRATOR),
        registrationExpiresAt);
  }
}
