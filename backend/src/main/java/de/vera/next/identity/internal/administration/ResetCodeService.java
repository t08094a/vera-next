package de.vera.next.identity.internal.administration;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountResets;
import de.vera.next.identity.internal.IdentityProblems;
import de.vera.next.identity.internal.Reauthentication;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.CurrentUser;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Reset codes created and revoked by administrators (003 US2, FR-010, FR-011, FR-015, FR-016).
 *
 * <p>Checks the renewed login, the own account and the daily limit; the changes and the checks that
 * need a consistent state run in {@link AccountResets}.
 */
@Service
public class ResetCodeService {

  private final AccountResets resets;
  private final AccountRepository accounts;
  private final AccountOverviewService overview;
  private final UsageLimiter limiter;
  private final SecurityEvents events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param resets the changes in one transaction
   * @param accounts the accounts
   * @param overview the view of accounts
   * @param limiter the daily limits
   * @param events security events
   * @param clock time source
   */
  ResetCodeService(
      AccountResets resets,
      AccountRepository accounts,
      AccountOverviewService overview,
      UsageLimiter limiter,
      SecurityEvents events,
      Clock clock) {
    this.resets = resets;
    this.accounts = accounts;
    this.overview = overview;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Creates a reset code for another account; the value is only in this answer.
   *
   * @param id the account
   * @param request the request
   * @return 201 with code, end of validity and account, or 403 without renewed login or for the own
   *     account
   * @throws ResourceNotAccessibleException if there is no such approved account
   * @throws StateConflictException {@code ACTOR_NOT_ACTIVE}, {@code LAST_ADMINISTRATOR} or {@code
   *     TOO_MANY_OPEN_RESET_CODES}
   */
  public ResponseEntity<?> create(UUID id, HttpServletRequest request) {
    if (!Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (target.equals(admin)) {
      denied(admin, target, request);
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "OWN_ACCOUNT");
    }
    limiter.requireAvailable(admin, UsageKind.RESET_CODE_CREATE);
    Instant counted = limiter.consume(admin, UsageKind.RESET_CODE_CREATE);
    AccountResets.Created created;
    try {
      created = resets.create(target, admin, request);
    } catch (RuntimeException failure) {
      limiter.release(admin, UsageKind.RESET_CODE_CREATE, counted);
      throw failure;
    }
    if (created.outcome() != AccountResets.CreateOutcome.CREATED) {
      limiter.release(admin, UsageKind.RESET_CODE_CREATE, counted);
    }
    return switch (created.outcome()) {
      case CREATED -> {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", created.code());
        body.put("expiresAt", String.valueOf(created.expiresAt()));
        body.put("account", overview.view(current(target)));
        yield ResponseEntity.status(HttpStatus.CREATED).body(body);
      }
      case NOT_FOUND -> throw new ResourceNotAccessibleException();
      case ACTOR_NOT_ACTIVE -> throw new StateConflictException("ACTOR_NOT_ACTIVE");
      case TOO_MANY_OPEN -> throw new StateConflictException("TOO_MANY_OPEN_RESET_CODES");
      case LAST_ADMINISTRATOR -> {
        denied(admin, target, request);
        throw new StateConflictException("LAST_ADMINISTRATOR");
      }
    };
  }

  /**
   * Revokes the open or expired reset code of another account; it uses its old factors again.
   *
   * @param id the account
   * @param request the request
   * @return 200 with the account, or 403 without renewed login or for the own account
   * @throws ResourceNotAccessibleException if there is no such approved account
   * @throws StateConflictException {@code NOT_RESET_PENDING} or {@code ACTOR_NOT_ACTIVE}
   */
  public ResponseEntity<?> revoke(UUID id, HttpServletRequest request) {
    if (!Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (target.equals(admin)) {
      denied(admin, target, request);
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "OWN_ACCOUNT");
    }
    return switch (resets.revoke(target, admin, request)) {
      case REVOKED -> ResponseEntity.ok(overview.view(current(target)));
      case NOT_FOUND -> throw new ResourceNotAccessibleException();
      case NOT_RESET_PENDING -> throw new StateConflictException("NOT_RESET_PENDING");
      case ACTOR_NOT_ACTIVE -> throw new StateConflictException("ACTOR_NOT_ACTIVE");
    };
  }

  /**
   * Reads an account after a change.
   *
   * @param target the account
   * @return the account
   * @throws ResourceNotAccessibleException if it no longer exists
   */
  private Account current(UserId target) {
    Account account = accounts.findById(target);
    if (account == null) {
      throw new ResourceNotAccessibleException();
    }
    return account;
  }

  /**
   * Records a refused change of the own account or of the last capable administrator.
   *
   * @param admin the administrator
   * @param target the account
   * @param request the request
   */
  private void denied(UserId admin, UserId target, HttpServletRequest request) {
    events.attempt(
        SecurityEventType.ACCESS_DENIED,
        admin,
        List.of(target.value().toString()),
        Map.of(),
        null,
        request);
  }
}
