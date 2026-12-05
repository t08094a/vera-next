package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.shared.Authorities;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * Result of the passkey step (FR-001, FR-003, FR-037, docs/adr/0004).
 *
 * <p>Spring Security merges the passkey login into the password step only if both belong to the
 * same user. A passkey of another account therefore arrives without the password factor; it is
 * treated as a failed attempt and the password step of the session is restored. A successful step
 * completes the login; if the success cannot be recorded, the login is refused.
 */
@Component
class PasskeyLoginHandlers {

  private static final org.slf4j.Logger LOG =
      org.slf4j.LoggerFactory.getLogger(PasskeyLoginHandlers.class);

  /** Request attribute with the authentication before the passkey step. */
  static final String PREVIOUS = PasskeyLoginHandlers.class.getName() + ".previous";

  private final AccountRepository accounts;
  private final LoginService logins;

  /**
   * Creates the handlers.
   *
   * @param accounts the accounts
   * @param logins the login
   */
  PasskeyLoginHandlers(AccountRepository accounts, LoginService logins) {
    this.accounts = accounts;
    this.logins = logins;
  }

  /**
   * Handler of a verified passkey answer.
   *
   * @return the handler
   */
  AuthenticationSuccessHandler success() {
    return this::succeeded;
  }

  /**
   * Handler of a rejected passkey answer.
   *
   * @return the handler
   */
  AuthenticationFailureHandler failure() {
    return this::failed;
  }

  /**
   * Completes the login or refuses a foreign passkey.
   *
   * @param request the request
   * @param response the response
   * @param authentication the merged authentication
   * @throws IOException if writing fails
   */
  private void succeeded(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    Authentication previous = previous(request);
    AccountPrincipal before = LoginSteps.principal(previous);
    AccountPrincipal after = LoginSteps.principal(authentication);
    boolean sameAccount =
        before != null
            && before.equals(after)
            && LoginSteps.factors(authentication).contains(Authorities.PASSWORD_FACTOR);
    Account account = before == null ? null : accounts.findById(before.id());
    if (!sameAccount || account == null || previous == null) {
      LOG.warn(
          "passkey_login_rejected reason=foreign_or_missing_password_step merged={}",
          LoginSteps.factors(authentication).contains(Authorities.PASSWORD_FACTOR));
      restore(previous, request, response);
      if (account != null) {
        logins.secondFactorFailed(account, SecurityFactor.PASSKEY, request);
      }
      IdentityProblems.write(response, HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
      return;
    }
    String refusal = LoginService.refusal(account);
    if (refusal != null) {
      try {
        logins.refuse(account, SecurityFactor.PASSKEY, request);
      } catch (SecurityEventNotRecordedException e) {
        IdentityProblems.write(
            response, HttpStatus.SERVICE_UNAVAILABLE, "SECURITY_EVENT_NOT_RECORDED");
        return;
      }
      IdentityProblems.write(response, HttpStatus.FORBIDDEN, refusal);
      return;
    }
    try {
      if (LoginSteps.factors(previous).contains(Authorities.PASSKEY_FACTOR)) {
        logins.reauthenticated(account, previous, SecurityFactor.PASSKEY, request, response);
      } else {
        logins.complete(account, previous, SecurityFactor.PASSKEY, request, response);
      }
    } catch (SecurityEventNotRecordedException e) {
      restore(previous, request, response);
      IdentityProblems.write(
          response, HttpStatus.SERVICE_UNAVAILABLE, "SECURITY_EVENT_NOT_RECORDED");
      return;
    }
    response.setStatus(HttpStatus.OK.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response
        .getOutputStream()
        .write(
            "{\"authenticated\":true,\"redirectUrl\":\"/mandate\"}"
                .getBytes(StandardCharsets.US_ASCII));
  }

  /**
   * Counts the failed passkey attempt; the password step stays in the session.
   *
   * @param request the request
   * @param response the response
   * @param exception the reason
   * @throws IOException if writing fails
   */
  private void failed(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    LOG.warn("passkey_login_failed cause={}", exception.getClass().getSimpleName());
    Authentication previous = previous(request);
    AccountPrincipal before = LoginSteps.principal(previous);
    Account account = before == null ? null : accounts.findById(before.id());
    if (account != null) {
      logins.secondFactorFailed(account, SecurityFactor.PASSKEY, request);
    }
    restore(previous, request, response);
    IdentityProblems.write(response, HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
  }

  /**
   * Returns the authentication before the passkey step.
   *
   * @param request the request
   * @return the password step, or null
   */
  private static @Nullable Authentication previous(HttpServletRequest request) {
    return request.getAttribute(PREVIOUS) instanceof Authentication authentication
        ? authentication
        : null;
  }

  /**
   * Puts the password step back into the session.
   *
   * @param previous the password step, or null to log out
   * @param request the request
   * @param response the response
   */
  private void restore(
      @Nullable Authentication previous, HttpServletRequest request, HttpServletResponse response) {
    if (previous == null) {
      SecurityContextHolder.clearContext();
      return;
    }
    logins.save(previous, request, response);
  }
}
