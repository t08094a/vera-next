package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.internal.webauthn.PasskeyStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Initial setup: own password, passkey, recovery codes (FR-005 to FR-007, FR-054, data-model.md:
 * accounts.status).
 *
 * <p>Each step is a conditional update on the expected status, so steps can neither be skipped nor
 * repeated. The passkey is registered through Spring Security's endpoints; this service checks that
 * one exists before the recovery codes.
 */
@Service
class InitialSetupService {

  /** Answer if the password was set concurrently; a state conflict, not a rejected input. */
  static final String STEP_ALREADY_COMPLETED = "STEP_ALREADY_COMPLETED";

  private final AccountRepository accounts;
  private final PasswordHashing hashing;
  private final PasswordPolicy policy;
  private final CompromisedPasswordCheck compromised;
  private final RecoveryCodes recoveryCodes;
  private final PasskeyStore passkeys;
  private final SecurityEvents events;
  private final LoginService logins;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param hashing password hashing
   * @param policy password rules
   * @param compromised check for compromised passwords
   * @param recoveryCodes recovery codes
   * @param passkeys registered passkeys
   * @param events security events
   * @param logins the login
   */
  InitialSetupService(
      AccountRepository accounts,
      PasswordHashing hashing,
      PasswordPolicy policy,
      CompromisedPasswordCheck compromised,
      RecoveryCodes recoveryCodes,
      PasskeyStore passkeys,
      SecurityEvents events,
      LoginService logins) {
    this.accounts = accounts;
    this.hashing = hashing;
    this.policy = policy;
    this.compromised = compromised;
    this.recoveryCodes = recoveryCodes;
    this.passkeys = passkeys;
    this.events = events;
    this.logins = logins;
  }

  /**
   * Replaces the start password.
   *
   * @param account the account in {@code PENDING_PASSWORD}
   * @param newPassword the own password exactly as entered
   * @param request the request
   * @return the rejection code of contracts/openapi.yaml, or empty if the password was set
   * @throws PasswordCheckUnavailableException if the compromised-password check is not possible
   */
  Optional<String> setOwnPassword(Account account, String newPassword, HttpServletRequest request) {
    Optional<String> violation = policy.check(newPassword, account.username());
    if (violation.isPresent()) {
      return violation;
    }
    if (hashing.matches(newPassword, account.passwordHash())) {
      return Optional.of("SAME_AS_START_PASSWORD");
    }
    if (compromised.isCompromised(newPassword)) {
      return Optional.of("COMPROMISED");
    }
    events.require(
        SecurityEventType.PASSWORD_CHANGED, account.id(), SecurityFactor.PASSWORD, request);
    if (!accounts.setOwnPassword(account.id(), hashing.hash(newPassword))) {
      return Optional.of(STEP_ALREADY_COMPLETED);
    }
    return Optional.empty();
  }

  /**
   * Creates the recovery codes after the first passkey; replaces codes of an earlier attempt.
   *
   * @param account the account in {@code PENDING_MFA}
   * @return the codes, or empty if no passkey is registered yet
   */
  Optional<List<String>> issueRecoveryCodes(Account account) {
    if (!passkeys.hasPasskey(account.webAuthnUserHandle())) {
      return Optional.empty();
    }
    RecoveryCodes.Issued issued = recoveryCodes.issue();
    accounts.replaceRecoveryCodes(account.id(), issued.stored().salt(), issued.stored().hashes());
    return Optional.of(issued.codes());
  }

  /**
   * Completes the setup once the codes are confirmed and logs the person in (scenario 6).
   *
   * @param account the account in {@code PENDING_MFA}
   * @param passwordStep the authentication of the password step
   * @param request the request
   * @param response the response
   * @return false if passkey or recovery codes are missing
   */
  boolean complete(
      Account account,
      Authentication passwordStep,
      HttpServletRequest request,
      HttpServletResponse response) {
    if (!passkeys.hasPasskey(account.webAuthnUserHandle()) || !account.hasRecoveryCodes()) {
      return false;
    }
    events.require(SecurityEventType.INITIAL_SETUP_COMPLETED, account.id(), null, request);
    if (!accounts.activate(account.id())) {
      return false;
    }
    logins.complete(account, passwordStep, SecurityFactor.PASSKEY, request, response);
    return true;
  }
}
