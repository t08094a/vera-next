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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Roles of approved accounts, managed by administrators (002 US6; FR-023; research R17).
 *
 * <p>Security assumptions: the filter chain lets only approved administrators with both factors
 * call these operations (research R7). A change needs a renewed login of at most 5 minutes, never
 * concerns the own account and never leaves the instance without an active administrator; the last
 * check runs in a transaction with the counter document {@code admins} (RoleChanges). Each granted
 * or taken role is recorded before the change.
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
   * Lists the approved accounts with their roles (contracts/openapi.yaml: AccountRoles).
   *
   * @return the accounts, by user name
   */
  public List<Map<String, Object>> listAccounts() {
    return accounts.listActive().stream()
        .map(account -> {
          Map<String, Object> body = new LinkedHashMap<>();
          body.put("id", account.id().value().toString());
          body.put("username", account.username());
          body.put("roles", account.roles().stream().map(Enum::name).sorted().toList());
          return body;
        })
        .toList();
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
    if (!Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (target.equals(admin)) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "OWN_ACCOUNT");
    }
    Account account = accounts.findById(target);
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
    // Events are written inside the transaction and only for a change that took effect (FR-021).
    RoleChanges.Result result =
        roles.set(
            target,
            wanted,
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
