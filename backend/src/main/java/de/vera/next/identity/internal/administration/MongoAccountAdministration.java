package de.vera.next.identity.internal.administration;

import de.vera.next.identity.AccountAdministration;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountLocking;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountResets;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/** {@link AccountAdministration} for the maintenance tool; the actor is always the operator. */
@Service
class MongoAccountAdministration implements AccountAdministration {

  /** Allowed note (data-model.md: Validierungsregeln, accounts.lock.note). */
  static final Pattern NOTE = Pattern.compile("[\\p{L}0-9 .,\\-/()]{1,200}");

  private final AccountRepository accounts;
  private final AccountLocking locking;
  private final AccountResets resets;

  /**
   * Creates the administration.
   *
   * @param accounts the accounts
   * @param locking the lock in one transaction
   * @param resets the reset codes in one transaction
   */
  MongoAccountAdministration(
      AccountRepository accounts, AccountLocking locking, AccountResets resets) {
    this.accounts = accounts;
    this.locking = locking;
    this.resets = resets;
  }

  /**
   * Creates a reset code as the operator.
   *
   * @param username the user name
   * @return the result with the value of the code
   */
  @Override
  public ResetCodeResult createResetCode(String username) {
    Account account = accounts.findByUsername(username);
    if (account == null) {
      return new ResetCodeResult(false, null, null);
    }
    AccountResets.Created created = resets.create(account.id(), null, null);
    return switch (created.outcome()) {
      case CREATED -> new ResetCodeResult(true, created.code(), created.expiresAt());
      case NOT_FOUND -> new ResetCodeResult(false, null, null);
      case TOO_MANY_OPEN -> throw new IllegalStateException("20 reset codes are open");
      // The operator is no account and may reset the last administrator (FR-014).
      case ACTOR_NOT_ACTIVE, LAST_ADMINISTRATOR ->
          throw new IllegalStateException("operator checked as account");
    };
  }

  /**
   * Locks an account as the operator.
   *
   * @param username the user name
   * @param note the note
   * @param confirmLastAdministrator whether the last capable administrator may be locked
   * @return the outcome
   */
  @Override
  public LockResult lock(String username, String note, boolean confirmLastAdministrator) {
    if (!NOTE.matcher(note).matches()) {
      throw new IllegalArgumentException(
          "Vermerk: 1 bis 200 Zeichen aus Buchstaben, Ziffern, Leerzeichen und .,-/()");
    }
    Account account = accounts.findByUsername(username);
    if (account == null) {
      return LockResult.NOT_FOUND;
    }
    return switch (locking.lock(account.id(), note, null, confirmLastAdministrator, null)) {
      case LOCKED -> LockResult.LOCKED;
      case NOT_FOUND -> LockResult.NOT_FOUND;
      // The operator is no account, so the check of the actor does not apply.
      case ACTOR_NOT_ACTIVE -> throw new IllegalStateException("operator checked as account");
      case ALREADY_LOCKED -> LockResult.ALREADY_LOCKED;
      case LAST_ADMINISTRATOR -> LockResult.LAST_ADMINISTRATOR;
    };
  }

  @Override
  public UnlockResult unlock(String username) {
    Account account = accounts.findByUsername(username);
    if (account == null) {
      return UnlockResult.NOT_FOUND;
    }
    return switch (locking.unlock(account.id(), null, null)) {
      case UNLOCKED -> UnlockResult.UNLOCKED;
      case NOT_FOUND -> UnlockResult.NOT_FOUND;
      case NOT_LOCKED -> UnlockResult.NOT_LOCKED;
      // The operator is no account, so the check of the actor does not apply.
      case ACTOR_NOT_ACTIVE -> throw new IllegalStateException("operator checked as account");
    };
  }
}
