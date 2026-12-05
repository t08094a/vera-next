package de.vera.next.identity.internal.administration;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountLocking;
import de.vera.next.identity.internal.AccountRepository;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Locking of accounts by administrators (003 US1, FR-005, FR-006, FR-015, FR-016).
 *
 * <p>Checks the renewed login, the own account and the daily limit; the lock itself and the checks
 * that need a consistent state run in {@link AccountLocking}.
 */
@Service
public class AccountLockService {

  private final AccountLocking locking;
  private final AccountRepository accounts;
  private final AccountOverviewService overview;
  private final UsageLimiter limiter;
  private final SecurityEvents events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param locking the lock in one transaction
   * @param accounts the accounts
   * @param overview the view of accounts
   * @param limiter the daily limits
   * @param events security events
   * @param clock time source
   */
  AccountLockService(
      AccountLocking locking,
      AccountRepository accounts,
      AccountOverviewService overview,
      UsageLimiter limiter,
      SecurityEvents events,
      Clock clock) {
    this.locking = locking;
    this.accounts = accounts;
    this.overview = overview;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Locks another account.
   *
   * @param id the account
   * @param note the validated note
   * @param request the request
   * @return 200 with the locked account, or 403 without renewed login or for the own account
   * @throws ResourceNotAccessibleException if there is no such approved account
   * @throws StateConflictException {@code ALREADY_LOCKED}, {@code ACTOR_NOT_ACTIVE} or {@code
   *     LAST_ADMINISTRATOR}
   */
  public ResponseEntity<?> lock(UUID id, String note, HttpServletRequest request) {
    Instant now = clock.instant();
    if (!Reauthentication.valid(request, now)) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (target.equals(admin)) {
      denied(admin, target, request);
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "OWN_ACCOUNT");
    }
    limiter.requireAvailable(admin, UsageKind.ACCOUNT_LOCK);
    Instant counted = limiter.consume(admin, UsageKind.ACCOUNT_LOCK);
    AccountLocking.Outcome outcome;
    try {
      outcome = locking.lock(target, note, admin, false, request);
    } catch (RuntimeException failure) {
      limiter.release(admin, UsageKind.ACCOUNT_LOCK, counted);
      throw failure;
    }
    if (outcome != AccountLocking.Outcome.LOCKED) {
      limiter.release(admin, UsageKind.ACCOUNT_LOCK, counted);
    }
    return switch (outcome) {
      case LOCKED -> {
        Account locked = accounts.findById(target);
        if (locked == null) {
          throw new ResourceNotAccessibleException();
        }
        yield ResponseEntity.ok(overview.view(locked));
      }
      case NOT_FOUND -> throw new ResourceNotAccessibleException();
      case ALREADY_LOCKED -> throw new StateConflictException("ALREADY_LOCKED");
      case ACTOR_NOT_ACTIVE -> throw new StateConflictException("ACTOR_NOT_ACTIVE");
      case LAST_ADMINISTRATOR -> {
        denied(admin, target, request);
        throw new StateConflictException("LAST_ADMINISTRATOR");
      }
    };
  }

  /**
   * Unlocks another account; it returns to its state before the lock (FR-009). There is no daily
   * limit (FR-015 limits locks and reset codes only).
   *
   * @param id the account
   * @param request the request
   * @return 200 with the unlocked account, or 403 without renewed login or for the own account
   * @throws ResourceNotAccessibleException if there is no such approved account
   * @throws StateConflictException {@code NOT_LOCKED} or {@code ACTOR_NOT_ACTIVE}
   */
  public ResponseEntity<?> unlock(UUID id, HttpServletRequest request) {
    if (!Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    UserId target = UserId.of(id);
    if (target.equals(admin)) {
      denied(admin, target, request);
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "OWN_ACCOUNT");
    }
    return switch (locking.unlock(target, admin, request)) {
      case UNLOCKED -> {
        Account unlocked = accounts.findById(target);
        if (unlocked == null) {
          throw new ResourceNotAccessibleException();
        }
        yield ResponseEntity.ok(overview.view(unlocked));
      }
      case NOT_FOUND -> throw new ResourceNotAccessibleException();
      case NOT_LOCKED -> throw new StateConflictException("NOT_LOCKED");
      case ACTOR_NOT_ACTIVE -> throw new StateConflictException("ACTOR_NOT_ACTIVE");
    };
  }

  /**
   * Records a refused lock or unlock of the own account or of the last capable administrator
   * (data-model.md: security_events).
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
