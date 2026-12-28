package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.internal.webauthn.PasskeyStore;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Management of the own access (US6, FR-049 to FR-052, FR-062; contracts/openapi.yaml, tag
 * account).
 *
 * <p>Changes of password and recovery codes need a renewed login with both factors at most 5
 * minutes ago; ending sessions needs at least the password given at most 5 minutes ago. Each change
 * is recorded first; if that fails, nothing changes. Ending sessions succeeds even if its event
 * cannot be recorded (FR-037).
 */
@Component
public class AccountService {

  private final AccountRepository accounts;
  private final PasswordHashing hashing;
  private final PasswordPolicy policy;
  private final CompromisedPasswordCheck compromised;
  private final RecoveryCodes recoveryCodes;
  private final PasskeyStore passkeys;
  private final KnownDevices devices;
  private final SessionDirectory sessions;
  private final LoginService logins;
  private final SecurityEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param hashing password hashing
   * @param policy password rules
   * @param compromised check of compromised passwords
   * @param recoveryCodes recovery codes
   * @param passkeys the passkeys
   * @param devices the known devices
   * @param sessions the sessions
   * @param logins the login, for new session IDs
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one part of the access
  AccountService(
      AccountRepository accounts,
      PasswordHashing hashing,
      PasswordPolicy policy,
      CompromisedPasswordCheck compromised,
      RecoveryCodes recoveryCodes,
      PasskeyStore passkeys,
      KnownDevices devices,
      SessionDirectory sessions,
      LoginService logins,
      SecurityEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.accounts = accounts;
    this.hashing = hashing;
    this.policy = policy;
    this.compromised = compromised;
    this.recoveryCodes = recoveryCodes;
    this.passkeys = passkeys;
    this.devices = devices;
    this.sessions = sessions;
    this.logins = logins;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Operation {@code changePassword} (FR-049, FR-006, FR-062).
   *
   * @param currentPassword the current password
   * @param newPassword the new password exactly as entered
   * @param request the request
   * @param response the response
   * @return 204, 403 without renewed login, or 503 if the compromise check is not possible
   * @throws ValidationFailedException if the current password is wrong or the new one is rejected
   */
  public ResponseEntity<Map<String, Object>> changePassword(
      String currentPassword,
      String newPassword,
      HttpServletRequest request,
      HttpServletResponse response) {
    Account account = account();
    if (account == null || !Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    // Counted and throttled like the login; during a wait the answer is the same (FR-003).
    if (!logins.confirmPassword(account, currentPassword, request)) {
      throw rejected("currentPassword", "WRONG_PASSWORD");
    }
    Optional<String> violation = policy.check(newPassword, account.username());
    if (violation.isPresent()) {
      throw rejected("newPassword", violation.get());
    }
    if (hashing.matches(newPassword, account.passwordHash())) {
      throw rejected("newPassword", "SAME_AS_CURRENT_PASSWORD");
    }
    try {
      if (compromised.isCompromised(newPassword)) {
        throw rejected("newPassword", "COMPROMISED");
      }
    } catch (PasswordCheckUnavailableException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_CHECK_UNAVAILABLE");
    }
    String hash = hashing.hash(newPassword);
    // Change and event in one transaction: an event only for a change that took effect, and no
    // change without its event (002 FR-021; review of PR #3).
    Boolean changed =
        TransactionRetries.run(() ->
            transactions.execute(status -> {
              if (!accounts.changePassword(account.id(), hash)) {
                return false;
              }
              events.requireInTransaction(
                  SecurityEventType.PASSWORD_CHANGED,
                  account.id(),
                  SecurityFactor.PASSWORD,
                  request);
              return true;
            }));
    if (!Boolean.TRUE.equals(changed)) {
      // The account was locked or rejected meanwhile; report it instead of a false success.
      return IdentityProblems.answer(HttpStatus.CONFLICT, "NOT_ACTIVE");
    }
    devices.forgetOthers(account.id(), request);
    logins.renewSessionId(request, response);
    return ResponseEntity.noContent().build();
  }

  /**
   * Operation {@code acknowledgeNotice}: removes the notice of an unlock (003 FR-009, research R9).
   * Answers 204 also when there was none.
   *
   * @return 204
   */
  public ResponseEntity<Map<String, Object>> acknowledgeNotice() {
    AccountPrincipal principal = principal();
    if (principal != null) {
      accounts.acknowledgeUnlockNotice(principal.id());
    }
    return ResponseEntity.noContent().build();
  }

  /**
   * Operation {@code getAccessHistory}: the last reset and the last lock period of the own account,
   * without note and actor (003 FR-020, contracts/openapi.yaml: AccessHistory).
   *
   * @return the history
   */
  public Map<String, @Nullable Object> accessHistory() {
    Account own = account();
    Map<String, @Nullable Object> history = new LinkedHashMap<>();
    Instant lastResetAt = own == null ? null : own.lastResetAt();
    LockPeriod lastLock = own == null ? null : own.lastLock();
    history.put("lastResetAt", lastResetAt == null ? null : lastResetAt.toString());
    history.put(
        "lastLock",
        lastLock == null
            ? null
            : Map.of(
                "lockedAt", lastLock.lockedAt().toString(),
                "unlockedAt", lastLock.unlockedAt().toString()));
    return history;
  }

  /**
   * Operation {@code listPasskeys}.
   *
   * @return the own passkeys
   */
  public List<Map<String, @Nullable Object>> listPasskeys() {
    AccountPrincipal principal = principal();
    if (principal == null) {
      return List.of();
    }
    return passkeys.findByUserId(new Bytes(principal.getId().getBytes())).stream()
        .map(AccountService::passkey)
        .toList();
  }

  /**
   * Operation {@code regenerateRecoveryCodes} (FR-050): the new codes replace all earlier ones.
   *
   * @param request the request
   * @return the ten codes, shown only in this answer, or 403 without renewed login
   */
  public ResponseEntity<Map<String, Object>> regenerateRecoveryCodes(HttpServletRequest request) {
    Account account = account();
    if (account == null || !Reauthentication.valid(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    events.require(SecurityEventType.RECOVERY_CODES_REGENERATED, account.id(), null, request);
    RecoveryCodes.Issued issued = recoveryCodes.issue();
    accounts.replaceRecoveryCodes(account.id(), issued.stored().salt(), issued.stored().hashes());
    return ResponseEntity.ok(Map.of("recoveryCodes", issued.codes()));
  }

  /**
   * Operation {@code listSessions} (FR-052).
   *
   * @param request the request
   * @return the active sessions of the account
   */
  public List<SessionDirectory.Entry> listSessions(HttpServletRequest request) {
    AccountPrincipal principal = principal();
    return principal == null ? List.of() : sessions.list(principal.getName(), currentId(request));
  }

  /**
   * Operation {@code terminateSession} (FR-052, FR-062).
   *
   * @param ref the reference of the session
   * @param request the request
   * @return 204, 403 without confirmation, or 404 for no own session
   */
  public ResponseEntity<Map<String, Object>> terminateSession(
      String ref, HttpServletRequest request) {
    AccountPrincipal principal = principal();
    if (principal == null || !Reauthentication.oneFactor(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    if (!sessions.end(principal.getName(), ref)) {
      return IdentityProblems.answer(HttpStatus.NOT_FOUND, "NOT_FOUND");
    }
    events.attempt(SecurityEventType.SESSION_REVOKED, principal.id(), null, request);
    return ResponseEntity.noContent().build();
  }

  /**
   * Operation {@code terminateOtherSessions} (FR-052, FR-062).
   *
   * @param request the request
   * @return 204, or 403 without confirmation
   */
  public ResponseEntity<Map<String, Object>> terminateOtherSessions(HttpServletRequest request) {
    AccountPrincipal principal = principal();
    if (principal == null || !Reauthentication.oneFactor(request, clock.instant())) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    sessions.endOthers(principal.getName(), currentId(request));
    events.attempt(SecurityEventType.SESSIONS_TERMINATED, principal.id(), null, request);
    return ResponseEntity.noContent().build();
  }

  /**
   * A rejected input of the password change.
   *
   * @param field the field
   * @param code the code
   * @return the exception, answered with 422 and recorded as {@code INPUT_REJECTED}
   */
  private static ValidationFailedException rejected(String field, String code) {
    return new ValidationFailedException(List.of(new FieldError(field, code)));
  }

  /**
   * One passkey of the overview.
   *
   * @param record the stored passkey
   * @return the fields of contracts/openapi.yaml
   */
  private static Map<String, @Nullable Object> passkey(CredentialRecord record) {
    Map<String, @Nullable Object> passkey = new LinkedHashMap<>();
    passkey.put("credentialId", record.getCredentialId().toBase64UrlString());
    passkey.put("label", record.getLabel());
    passkey.put("createdAt", record.getCreated().toString());
    passkey.put("lastUsedAt", record.getLastUsed().toString());
    return passkey;
  }

  /**
   * The logged in principal.
   *
   * @return the principal, or null
   */
  private static @Nullable AccountPrincipal principal() {
    return LoginSteps.principal(SecurityContextHolder.getContext().getAuthentication());
  }

  /**
   * The logged in account.
   *
   * @return the account, or null
   */
  private @Nullable Account account() {
    AccountPrincipal principal = principal();
    return principal == null ? null : accounts.findById(principal.id());
  }

  /**
   * ID of the session of the request.
   *
   * @param request the request
   * @return the ID, or null
   */
  private static @Nullable String currentId(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    return session == null ? null : session.getId();
  }
}
