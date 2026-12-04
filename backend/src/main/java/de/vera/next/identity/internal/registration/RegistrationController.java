package de.vera.next.identity.internal.registration;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountPrincipal;
import de.vera.next.identity.internal.AccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the account creation (002 contracts/openapi.yaml, tag registration; US2).
 *
 * <p>Only translates between HTTP and {@link RegistrationService}; the filter chain allows each
 * endpoint only in its login step (research R7). Unknown fields are refused with 400, so role,
 * status and user name can never be given (FR-013).
 */
@RestController
@RequestMapping("/api/registration")
class RegistrationController {

  private final RegistrationService registrations;
  private final AccountRepository accounts;

  /**
   * Creates the controller.
   *
   * @param registrations the service
   * @param accounts the accounts, for the provisional record on abort
   */
  RegistrationController(RegistrationService registrations, AccountRepository accounts) {
    this.registrations = registrations;
    this.accounts = accounts;
  }

  /**
   * Operation {@code redeemInvitation}.
   *
   * @param body the code
   * @param request the request
   * @param response the response
   * @return the AuthState or a problem
   */
  @PostMapping("/invitation")
  ResponseEntity<Map<String, Object>> redeem(
      @Valid @RequestBody CodeRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return registrations.redeem(body.code(), request, response);
  }

  /**
   * Operation {@code setRegistrationPassword}.
   *
   * @param body the new password
   * @param request the request
   * @param response the response
   * @return the AuthState or a problem
   */
  @PostMapping("/password")
  ResponseEntity<Map<String, Object>> password(
      @Valid @RequestBody PasswordRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return registrations.setPassword(body.newPassword(), request, response);
  }

  /**
   * Operation {@code abortRegistration}.
   *
   * @param request the request
   * @return 204
   */
  @DeleteMapping
  ResponseEntity<Void> abort(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    Account account =
        authentication != null
                && authentication.getPrincipal() instanceof AccountPrincipal principal
            ? accounts.findById(principal.id())
            : null;
    registrations.abort(account, request);
    return ResponseEntity.noContent().build();
  }

  /**
   * Body of {@code redeemInvitation} (data-model.md: Validierungsregeln {@code code}); {@link
   * #toString()} hides the code.
   *
   * @param code the entered code, at most 32 characters
   */
  record CodeRequest(@NotNull @Size(min = 1, max = 32) String code) {

    /**
     * Hides the code.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "CodeRequest[redacted]";
    }
  }

  /**
   * Body of {@code setRegistrationPassword}; {@link #toString()} hides the password. The length is
   * checked by the password rules, so it is reported as their reason.
   *
   * @param newPassword the new password
   */
  record PasswordRequest(@NotNull @Size(max = 1024) String newPassword) {

    /**
     * Hides the password.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "PasswordRequest[redacted]";
    }
  }
}
