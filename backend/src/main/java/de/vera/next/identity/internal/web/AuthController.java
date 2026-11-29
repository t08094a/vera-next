package de.vera.next.identity.internal.web;

import de.vera.next.identity.internal.AuthFlow;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login endpoints of contracts/openapi.yaml ({@code getSession}, {@code login}, {@code
 * setInitialPassword}, {@code createInitialRecoveryCodes}, {@code acknowledgeRecoveryCodes}, {@code
 * useRecoveryCode}, {@code logout}). Which step may call which endpoint is decided by the security
 * configuration; this controller only checks the input format and delegates.
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

  private final AuthFlow flow;

  /**
   * Creates the controller.
   *
   * @param flow the login flow
   */
  AuthController(AuthFlow flow) {
    this.flow = flow;
  }

  /**
   * Returns the login state and sets the CSRF cookie.
   *
   * @param request the request
   * @return the AuthState
   */
  @GetMapping("/session")
  Map<String, Object> session(HttpServletRequest request) {
    return flow.state(request);
  }

  /**
   * First factor.
   *
   * @param body user name and password
   * @param request the request
   * @param response the response
   * @return the AuthState, or a neutral 401
   */
  @PostMapping("/login")
  ResponseEntity<Map<String, Object>> login(
      @Valid @RequestBody LoginRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return flow.login(body.username(), body.password(), request, response);
  }

  /**
   * Replaces the start password.
   *
   * @param body the own password
   * @param request the request
   * @return the AuthState, 422 with the reason, or 503
   */
  @PostMapping("/initial-password")
  ResponseEntity<Map<String, Object>> initialPassword(
      @Valid @RequestBody InitialPasswordRequest body, HttpServletRequest request) {
    return flow.setInitialPassword(body.newPassword(), request);
  }

  /**
   * Creates the recovery codes of the initial setup.
   *
   * @return the codes, or 403 without passkey
   */
  @PostMapping("/recovery-codes")
  ResponseEntity<Map<String, Object>> recoveryCodes() {
    return flow.issueRecoveryCodes();
  }

  /**
   * Confirms the recovery codes and completes the setup.
   *
   * @param request the request
   * @param response the response
   * @return the AuthState, or 403 if passkey or codes are missing
   */
  @PostMapping("/recovery-codes/acknowledge")
  ResponseEntity<Map<String, Object>> acknowledge(
      HttpServletRequest request, HttpServletResponse response) {
    return flow.completeSetup(request, response);
  }

  /**
   * Recovery code instead of the passkey.
   *
   * @param body the code
   * @param request the request
   * @param response the response
   * @return the AuthState, or 401
   */
  @PostMapping("/recovery-code")
  ResponseEntity<Map<String, Object>> recoveryCode(
      @Valid @RequestBody RecoveryCodeRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return flow.useRecoveryCode(body.recoveryCode(), request, response);
  }

  /**
   * Ends the session; the device cookie stays.
   *
   * @param request the request
   * @param response the response
   * @return 204
   */
  @PostMapping("/logout")
  ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
    flow.logout(request, response);
    return ResponseEntity.noContent().build();
  }

  /**
   * Body of {@code login}.
   *
   * @param username user name of data-model.md: accounts.username
   * @param password password, 1 to 128 characters
   */
  record LoginRequest(
      @NotNull @Pattern(regexp = "[a-z0-9._-]{3,64}") String username,
      @NotNull @Size(min = 1, max = 128) String password) {

    /**
     * Returns a text without the password.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "LoginRequest[redacted]";
    }
  }

  /**
   * Body of {@code setInitialPassword}; length rules are answered with 422 by the policy.
   *
   * @param newPassword the own password
   */
  record InitialPasswordRequest(@NotNull @Size(max = 1024) String newPassword) {

    /**
     * Returns a text without the password.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "InitialPasswordRequest[redacted]";
    }
  }

  /**
   * Body of {@code useRecoveryCode}.
   *
   * @param recoveryCode 26 Base32 characters
   */
  record RecoveryCodeRequest(@NotNull @Pattern(regexp = "[A-Z2-7]{26}") String recoveryCode) {

    /**
     * Returns a text without the code.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "RecoveryCodeRequest[redacted]";
    }
  }
}
