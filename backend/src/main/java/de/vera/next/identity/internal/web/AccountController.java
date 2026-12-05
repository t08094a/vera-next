package de.vera.next.identity.internal.web;

import de.vera.next.identity.internal.AccountService;
import de.vera.next.identity.internal.AuthFlow;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the own access (contracts/openapi.yaml, tag account; US6).
 *
 * <p>Only translates between HTTP and {@link AccountService} and {@link AuthFlow}; the filter chain
 * allows them only to fully logged in trusted persons.
 */
@RestController
@RequestMapping("/api/account")
class AccountController {

  private final AccountService account;
  private final AuthFlow flow;

  /**
   * Creates the controller.
   *
   * @param account management of the access
   * @param flow the login flow, for the renewed login
   */
  AccountController(AccountService account, AuthFlow flow) {
    this.account = account;
    this.flow = flow;
  }

  /**
   * Operation {@code reauthenticate}: password step of a renewed login.
   *
   * @param body the password
   * @param request the request
   * @return the AuthState, or 401
   */
  @PostMapping("/reauthentication")
  ResponseEntity<Map<String, Object>> reauthenticate(
      @Valid @RequestBody PasswordRequest body, HttpServletRequest request) {
    return flow.reauthenticate(body.password(), request);
  }

  /**
   * Operation {@code changePassword}.
   *
   * @param body current and new password
   * @param request the request
   * @param response the response
   * @return 204, or a problem
   */
  @PutMapping("/password")
  ResponseEntity<Map<String, Object>> changePassword(
      @Valid @RequestBody PasswordChangeRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return account.changePassword(body.currentPassword(), body.newPassword(), request, response);
  }

  /**
   * Operation {@code listPasskeys}.
   *
   * @return the own passkeys
   */
  @GetMapping("/passkeys")
  List<Map<String, @Nullable Object>> passkeys() {
    return account.listPasskeys();
  }

  /**
   * Operation {@code regenerateRecoveryCodes}.
   *
   * @param request the request
   * @return the new codes
   */
  @PostMapping("/recovery-codes")
  ResponseEntity<Map<String, Object>> recoveryCodes(HttpServletRequest request) {
    return account.regenerateRecoveryCodes(request);
  }

  /**
   * Operation {@code acknowledgeNotice} (003 FR-009).
   *
   * @return 204
   */
  @PostMapping("/notice/acknowledgement")
  ResponseEntity<Map<String, Object>> acknowledgeNotice() {
    return account.acknowledgeNotice();
  }

  /**
   * Operation {@code getAccessHistory} (003 FR-020).
   *
   * @return the last reset and the last lock period
   */
  @GetMapping("/access-history")
  Map<String, @Nullable Object> accessHistory() {
    return account.accessHistory();
  }

  /**
   * Operation {@code listSessions}.
   *
   * @param request the request
   * @return the active sessions
   */
  @GetMapping("/sessions")
  List<SessionAnswer> sessions(HttpServletRequest request) {
    return account.listSessions(request).stream().map(SessionAnswer::of).toList();
  }

  /**
   * Operation {@code terminateOtherSessions}.
   *
   * @param request the request
   * @return 204, or 403
   */
  @PostMapping("/sessions/terminate-others")
  ResponseEntity<Map<String, Object>> terminateOthers(HttpServletRequest request) {
    return account.terminateOtherSessions(request);
  }

  /**
   * Operation {@code terminateSession}.
   *
   * @param sessionRef the reference of the session
   * @param request the request
   * @return 204, 403 or 404
   */
  @DeleteMapping("/sessions/{sessionRef}")
  ResponseEntity<Map<String, Object>> terminate(
      @PathVariable String sessionRef, HttpServletRequest request) {
    return account.terminateSession(sessionRef, request);
  }

  /**
   * Body of {@code reauthenticate}; {@link #toString()} hides the password.
   *
   * @param password the password
   */
  record PasswordRequest(@NotNull @Size(min = 1, max = 128) String password) {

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

  /**
   * Body of {@code changePassword}; {@link #toString()} hides both passwords. The length of the new
   * password is checked by the password rules, so it is reported as field error.
   *
   * @param currentPassword the current password
   * @param newPassword the new password
   */
  record PasswordChangeRequest(
      @NotNull @Size(min = 1, max = 128) String currentPassword,
      @NotNull @Size(max = 1024) String newPassword) {

    /**
     * Hides the passwords.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "PasswordChangeRequest[redacted]";
    }
  }

  /**
   * One session of the overview (contracts/openapi.yaml: listSessions).
   *
   * @param sessionRef the reference, not the session ID
   * @param createdAt creation as ISO time
   * @param lastAccessAt last request as ISO time
   * @param userAgent browser of the login
   * @param sourceAddress address of the login
   * @param current whether it is the session of the request
   */
  record SessionAnswer(
      String sessionRef,
      String createdAt,
      String lastAccessAt,
      @Nullable String userAgent,
      @Nullable String sourceAddress,
      boolean current) {

    /**
     * Converts an entry of the directory.
     *
     * @param entry the entry
     * @return the answer
     */
    static SessionAnswer of(de.vera.next.identity.internal.SessionDirectory.Entry entry) {
      return new SessionAnswer(
          entry.sessionRef(),
          entry.createdAt().toString(),
          entry.lastAccessAt().toString(),
          entry.userAgent(),
          entry.sourceAddress(),
          entry.current());
    }
  }
}
