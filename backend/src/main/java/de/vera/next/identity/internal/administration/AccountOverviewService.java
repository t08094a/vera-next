package de.vera.next.identity.internal.administration;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountLock;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The overview of accounts for administrators (003 US4, FR-004, research R11): approved accounts
 * and accounts waiting for a reset, locked or not, by user name.
 */
@Service
public class AccountOverviewService {

  /** Shown as actor of a lock by the operator or taken over from an earlier version. */
  static final String OPERATOR = "Betreiber";

  private final AccountRepository accounts;
  private final InvitationRepository invitations;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param invitations the codes, for the end of a reset code
   */
  AccountOverviewService(AccountRepository accounts, InvitationRepository invitations) {
    this.accounts = accounts;
    this.invitations = invitations;
  }

  /**
   * Lists the managed accounts.
   *
   * @return one row per account in status {@code ACTIVE} or {@code RESET_PENDING}, by user name
   */
  public List<ManagedAccountView> list() {
    Map<String, @Nullable String> actors = new HashMap<>();
    return accounts.listManaged().stream().map(account -> view(account, actors)).toList();
  }

  /**
   * Builds the row of one account.
   *
   * @param account the account
   * @return the row
   */
  public ManagedAccountView view(Account account) {
    return view(account, new HashMap<>());
  }

  /**
   * Builds the row of one account.
   *
   * @param account the account
   * @param actors user names of actors already read, by stored actor
   * @return the row
   */
  private ManagedAccountView view(Account account, Map<String, @Nullable String> actors) {
    AccountLock lock = account.lock();
    Instant resetEnd =
        account.status() == AccountStatus.RESET_PENDING
            ? invitations.findCurrentReset(account.id()).map(Invitation::expiresAt).orElse(null)
            : null;
    return new ManagedAccountView(
        account.id().value().toString(),
        account.username(),
        account.roles().stream().map(Enum::name).sorted().toList(),
        account.status().name(),
        lock != null,
        lock == null ? null : lock.lockedAt().toString(),
        lock == null ? null : actors.computeIfAbsent(lock.lockedBy(), this::actorName),
        lock == null ? null : lock.note(),
        resetEnd == null ? null : resetEnd.toString());
  }

  /**
   * Resolves the stored actor of a lock to what administrators see.
   *
   * @param lockedBy account ID of an administrator, {@code OPERATOR} or {@code SYSTEM}
   * @return the user name, {@code Betreiber}, or null if the administrator is unknown
   */
  private @Nullable String actorName(String lockedBy) {
    if (AccountLock.OPERATOR.equals(lockedBy) || AccountLock.SYSTEM.equals(lockedBy)) {
      return OPERATOR;
    }
    try {
      Account actor = accounts.findById(UserId.of(UUID.fromString(lockedBy)));
      return actor == null ? null : actor.username();
    } catch (IllegalArgumentException malformed) {
      return null;
    }
  }
}
