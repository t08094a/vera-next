package de.vera.next.identity.internal.registration;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.AccountRole;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.IdentityProblems;
import de.vera.next.identity.internal.Reauthentication;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.RoleDiff;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.CurrentUser;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Roles of approved accounts, managed by administrators (002 US6; FR-023; research R17).
 *
 * <p>Security assumptions: the filter chain lets only approved administrators with both factors
 * call these operations (research R7). A change needs a renewed login of at most 5 minutes, never
 * concerns the own account except for the role „Export“ (005 FR-018), and never leaves the instance
 * without an active administrator; refused attempts are recorded; the last check runs in a
 * transaction with the counter document {@code admins} (RoleChanges). Each granted or taken role is
 * recorded before the change.
 */
@Service
public class RoleManagementService {

  private final AccountRepository accounts;
  private final RoleChanges roles;
  private final SecurityEvents events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param roles guarded changes of roles
   * @param events security events
   * @param clock time source
   */
  RoleManagementService(
      AccountRepository accounts, RoleChanges roles, SecurityEvents events, Clock clock) {
    this.accounts = accounts;
    this.roles = roles;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Sets the roles of another approved account.
   *
   * @param id the account
   * @param requested the complete new set of roles, not empty
   * @param request the request
   * @return 204, or 403 without renewed login or for the own account
   * @throws ResourceNotAccessibleException if there is no such account
   * @throws StateConflictException {@code NOT_ACTIVE} or {@code LAST_ADMINISTRATOR}
   */
  public ResponseEntity<Map<String, Object>> changeRoles(
      UUID id, Set<AccountRole> requested, HttpServletRequest request) {
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (!Reauthentication.valid(request, clock.instant())) {
      return rejected(admin, target, "REAUTHENTICATION_REQUIRED", request);
    }
    Account account = accounts.findById(target);
    if (target.equals(admin)
        && (account == null || !onlySelfGrantableChanges(account.roles(), requested))) {
      return rejected(admin, target, "OWN_ACCOUNT", request);
    }
    if (account == null || account.status() == AccountStatus.REGISTERING) {
      throw new ResourceNotAccessibleException();
    }
    // Locked accounts and accounts waiting for a reset keep their roles unchanged (003 FR-002).
    if (account.status() != AccountStatus.ACTIVE || account.locked()) {
      throw new StateConflictException("NOT_ACTIVE");
    }
    if (account.roles().contains(AccountRole.ADMINISTRATOR)
        && !requested.contains(AccountRole.ADMINISTRATOR)
        && roles.activeAdministrators() <= 1) {
      throw new StateConflictException("LAST_ADMINISTRATOR");
    }
    Set<AccountRole> wanted = EnumSet.noneOf(AccountRole.class);
    wanted.addAll(requested);
    // On the own account only the roles „Export“ and „Lastschrift“ are taken from the request;
    // every other role is the one stored when the transaction reads it, so a concurrent change by
    // another administrator is never undone (005 FR-018, 009 FR-001, security-review.md).
    UnaryOperator<Set<AccountRole>> change =
        target.equals(admin) ? stored -> withSelfGrantable(stored, wanted) : stored -> wanted;
    // Events are written inside the transaction and only for a change that took effect (FR-021).
    RoleChanges.Result result =
        roles.change(
            target,
            change,
            (before, after) -> {
              for (AccountRole role : RoleDiff.added(before, after)) {
                record(SecurityEventType.ROLE_GRANTED, admin, target, role, request);
              }
              for (AccountRole role : RoleDiff.added(after, before)) {
                record(SecurityEventType.ROLE_REVOKED, admin, target, role, request);
              }
            });
    return switch (result) {
      case CHANGED, UNCHANGED -> ResponseEntity.noContent().build();
      case LAST_ADMINISTRATOR -> throw new StateConflictException("LAST_ADMINISTRATOR");
      case NOT_ACTIVE, NO_ROLE -> throw new StateConflictException("NOT_ACTIVE");
    };
  }

  /** Roles an administrator may give to or take from the own account (005 FR-018, 009 FR-001). */
  private static final Set<AccountRole> SELF_GRANTABLE =
      EnumSet.of(AccountRole.EXPORT, AccountRole.DIRECT_DEBIT);

  /**
   * Tells whether a change of the own account only adds or removes the roles „Export“ and
   * „Lastschrift“ (005 FR-018, 009 FR-001).
   *
   * @param current the roles of the account
   * @param requested the new roles
   * @return whether every other role stays as it is
   */
  private static boolean onlySelfGrantableChanges(
      Set<AccountRole> current, Set<AccountRole> requested) {
    Set<AccountRole> before = EnumSet.noneOf(AccountRole.class);
    before.addAll(current);
    before.removeAll(SELF_GRANTABLE);
    Set<AccountRole> after = EnumSet.noneOf(AccountRole.class);
    after.addAll(requested);
    after.removeAll(SELF_GRANTABLE);
    return before.equals(after);
  }

  /**
   * The stored roles with the self-grantable roles as requested.
   *
   * @param stored the roles read in the transaction
   * @param wanted the requested roles
   * @return the new roles
   */
  private static Set<AccountRole> withSelfGrantable(
      Set<AccountRole> stored, Set<AccountRole> wanted) {
    Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
    roles.addAll(stored);
    for (AccountRole role : SELF_GRANTABLE) {
      if (wanted.contains(role)) {
        roles.add(role);
      } else {
        roles.remove(role);
      }
    }
    return roles;
  }

  /**
   * Records and answers a refused change (005 FR-018).
   *
   * @param admin the administrator
   * @param target the account
   * @param reason the problem code
   * @param request the request
   * @return 403 with the code
   */
  private ResponseEntity<Map<String, Object>> rejected(
      UserId admin, UserId target, String reason, HttpServletRequest request) {
    events.attempt(
        SecurityEventType.ROLE_CHANGE_REJECTED,
        admin,
        List.of(target.value().toString()),
        Map.of(SecurityEvent.DETAIL_REASON, reason),
        null,
        request);
    return IdentityProblems.answer(HttpStatus.FORBIDDEN, reason);
  }

  /**
   * Records a granted or taken role.
   *
   * @param type the event type
   * @param admin the administrator
   * @param target the changed account
   * @param role the role
   * @param request the request
   */
  private void record(
      SecurityEventType type,
      UserId admin,
      UserId target,
      AccountRole role,
      HttpServletRequest request) {
    events.requireInTransaction(
        type,
        admin,
        List.of(target.value().toString()),
        Map.of(SecurityEvent.DETAIL_ROLE, role.name()),
        null,
        request);
  }
}
