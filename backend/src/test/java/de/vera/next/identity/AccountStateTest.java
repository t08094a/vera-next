package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountLock;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.PendingReset;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * States of an account and whether they allow a login or a running session (002 tasks.md T009,
 * data-model.md: accounts.status, accounts.registrationExpiresAt, accounts.roles; 003 tasks.md
 * T007, data-model.md: accounts.lock, accounts.reset).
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
   * A locked account passes the password step like an active one, so the first answer reveals
   * nothing, but keeps no session and no roles (003 FR-006, FR-007, research R2, R8).
   */
  @Test
  @DisplayName("gesperrtes Konto: Passwortschritt möglich, keine Sitzung, keine Rollen")
  void lockedAccountPassesPasswordStepOnly() {
    Account locked = locked(AccountStatus.ACTIVE);

    assertThat(locked.locked()).isTrue();
    assertThat(locked.canLogIn(NOW)).isTrue();
    assertThat(locked.sessionValid(NOW)).isFalse();
    assertThat(locked.effectiveRoles()).isEmpty();
    assertThat(locked.capableAdministrator()).isFalse();
  }

  /**
   * An account waiting for a reset passes the password step with its old factors, but keeps no
   * session and no roles (003 FR-011, research R3).
   */
  @Test
  @DisplayName("Zurücksetzen ausstehend: Passwortschritt möglich, keine Sitzung, keine Rollen")
  void resetPendingPassesPasswordStepOnly() {
    Account pending = account(AccountStatus.RESET_PENDING, null);

    assertThat(pending.canLogIn(NOW)).isTrue();
    assertThat(pending.sessionValid(NOW)).isFalse();
    assertThat(pending.effectiveRoles()).isEmpty();
    assertThat(pending.capableAdministrator()).isFalse();
  }

  /**
   * A running reset continues only while it is not expired and the account is not locked (003
   * FR-013, data-model.md: accounts.reset.expiresAt).
   */
  @Test
  @DisplayName("Neueinrichtung läuft nur bis zur Frist und nur ohne Sperre")
  void resetRunsUntilDeadlineAndNotWhenLocked() {
    PendingReset reset = new PendingReset("neuer-hash", NOW.plus(Duration.ofMinutes(5)));
    Account running = with(account(AccountStatus.RESET_PENDING, null), null, reset);
    Account expired =
        with(account(AccountStatus.RESET_PENDING, null), null, new PendingReset("neuer-hash", NOW));
    Account locked = with(locked(AccountStatus.RESET_PENDING), lock(), reset);

    assertThat(running.resetRunning(NOW)).isTrue();
    assertThat(expired.resetRunning(NOW)).isFalse();
    assertThat(locked.resetRunning(NOW)).isFalse();
    assertThat(account(AccountStatus.RESET_PENDING, null).resetRunning(NOW)).isFalse();
  }

  /** A capable administrator is approved, not locked and not waiting for a reset (003 FR-008). */
  @Test
  @DisplayName("handlungsfähiger Administrator: freigeschaltet, nicht gesperrt, kein Zurücksetzen")
  void capableAdministrator() {
    assertThat(account(AccountStatus.ACTIVE, null).capableAdministrator()).isTrue();
    assertThat(account(AccountStatus.PENDING_APPROVAL, null).capableAdministrator()).isFalse();
  }

  /** The pending password hash never appears in the text of a reset (003 plan T-K10). */
  @Test
  @DisplayName("vorläufiger Passwort-Hash erscheint nicht im Text")
  void pendingResetHidesHash() {
    assertThat(new PendingReset("geheimer-hash", NOW).toString()).doesNotContain("geheimer-hash");
  }

  /**
   * Builds a locked account with both roles.
   *
   * @param status the status
   * @return the account
   */
  private static Account locked(AccountStatus status) {
    return with(account(status, null), lock(), null);
  }

  /**
   * Returns a lock by an administrator.
   *
   * @return the lock
   */
  private static AccountLock lock() {
    return new AccountLock(NOW.minusSeconds(60), UserId.random().toString(), "Verdacht");
  }

  /**
   * Copies an account with lock and reset.
   *
   * @param account the account
   * @param lock the lock, or null
   * @param reset the running reset, or null
   * @return the copy
   */
  private static Account with(
      Account account, @Nullable AccountLock lock, @Nullable PendingReset reset) {
    return new Account(
        account.id(),
        account.username(),
        account.status(),
        account.passwordHash(),
        account.setupDeadline(),
        account.webAuthnUserHandle(),
        account.hasRecoveryCodes(),
        account.lastLoginAt(),
        account.failedSinceLastLogin(),
        account.roles(),
        account.registrationExpiresAt(),
        lock,
        reset,
        null,
        false,
        null);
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
