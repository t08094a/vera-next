package de.vera.next.identity.internal.reset;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints of the reset without login (003 contracts/openapi.yaml, tag reset). */
@RestController
@RequestMapping("/api/reset")
class ResetController {

  /** Largest raw input accepted at all; longer user names and codes count as wrong entries. */
  private static final int MAX_RAW = 1024;

  private final ResetService resets;

  /**
   * Creates the controller.
   *
   * @param resets the service
   */
  ResetController(ResetService resets) {
    this.resets = resets;
  }

  /**
   * Operation {@code redeemResetCode}.
   *
   * @param body user name and code
   * @param request the request
   * @param response the response
   * @return the AuthState or a problem
   */
  @PostMapping("/code")
  ResponseEntity<Map<String, Object>> redeem(
      @Valid @RequestBody CodeRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    return resets.redeem(body.username(), body.code(), request, response);
  }

  /**
   * Operation {@code setResetPassword}.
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
    return resets.setPassword(body.newPassword(), request, response);
  }

  /**
   * Operation {@code abortReset}.
   *
   * @param request the request
   * @return 204
   */
  @DeleteMapping
  ResponseEntity<Void> abort(HttpServletRequest request) {
    resets.abort(request);
    return ResponseEntity.noContent().build();
  }

  /**
   * Body of {@code redeemResetCode} (data-model.md: Validierungsregeln {@code username}, {@code
   * code}); too long values are checked by the service and count as a wrong entry. {@link
   * #toString()} hides both.
   *
   * @param username the entered user name
   * @param code the entered code
   */
  record CodeRequest(
      @NotNull @Size(max = MAX_RAW) String username, @NotNull @Size(max = MAX_RAW) String code) {

    /**
     * Hides user name and code.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "CodeRequest[redacted]";
    }
  }

  /**
   * Body of {@code setResetPassword}; {@link #toString()} hides the password.
   *
   * @param newPassword the new password
   */
  record PasswordRequest(@NotNull @Size(max = MAX_RAW) String newPassword) {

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
