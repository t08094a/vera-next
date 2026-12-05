package de.vera.next.identity.internal.administration;

import de.vera.next.identity.AccountAdministration;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountLocking;
import de.vera.next.identity.internal.AccountRepository;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/** {@link AccountAdministration} for the maintenance tool; the actor is always the operator. */
@Service
class MongoAccountAdministration implements AccountAdministration {

  /** Allowed note (data-model.md: Validierungsregeln, accounts.lock.note). */
  static final Pattern NOTE = Pattern.compile("[\\p{L}0-9 .,\\-/()]{1,200}");

  private final AccountRepository accounts;
  private final AccountLocking locking;

  /**
   * Creates the administration.
   *
   * @param accounts the accounts
   * @param locking the lock in one transaction
   */
  MongoAccountAdministration(AccountRepository accounts, AccountLocking locking) {
    this.accounts = accounts;
    this.locking = locking;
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
}
