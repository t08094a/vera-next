package de.vera.next.identity.internal.administration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the account administration (003 contracts/openapi.yaml, research R11).
 *
 * <p>Only translates between HTTP and the services; the filter chain admits only capable
 * administrators with both factors (FR-001, FR-008).
 */
@RestController
@RequestMapping("/api/admin/accounts")
class AccountAdministrationController {

  private final AccountOverviewService overview;
  private final AccountLockService locks;
  private final ResetCodeService resetCodes;

  /**
   * Creates the controller.
   *
   * @param overview the overview of accounts
   * @param locks the locking of accounts
   * @param resetCodes the reset codes
   */
  AccountAdministrationController(
      AccountOverviewService overview, AccountLockService locks, ResetCodeService resetCodes) {
    this.overview = overview;
    this.locks = locks;
    this.resetCodes = resetCodes;
  }

  /**
   * {@code listAccounts}: the overview of accounts (FR-004).
   *
   * @return the accounts, by user name
   */
  @GetMapping
  List<ManagedAccountView> list() {
    return overview.list();
  }

  /**
   * {@code lockAccount}: locks another account (FR-005, FR-006).
   *
   * @param accountId the account
   * @param body the note
   * @param request the request
   * @return 200 with the account, or a problem
   */
  @PostMapping("/{accountId}/lock")
  ResponseEntity<?> lock(
      @PathVariable UUID accountId,
      @Valid @RequestBody LockRequest body,
      HttpServletRequest request) {
    return locks.lock(accountId, body.note(), request);
  }

  /**
   * {@code unlockAccount}: ends the lock of another account (FR-009).
   *
   * @param accountId the account
   * @param request the request
   * @return 200 with the account, or a problem
   */
  @PostMapping("/{accountId}/unlock")
  ResponseEntity<?> unlock(@PathVariable UUID accountId, HttpServletRequest request) {
    return locks.unlock(accountId, request);
  }

  /**
   * {@code createResetCode}: creates a reset code for another account (FR-010, FR-011).
   *
   * @param accountId the account
   * @param request the request
   * @return 201 with the code, or a problem
   */
  @PostMapping("/{accountId}/reset-code")
  ResponseEntity<?> createResetCode(@PathVariable UUID accountId, HttpServletRequest request) {
    return resetCodes.create(accountId, request);
  }

  /**
   * {@code revokeResetCode}: revokes the open or expired reset code of another account (FR-010).
   *
   * @param accountId the account
   * @param request the request
   * @return 200 with the account, or a problem
   */
  @PostMapping("/{accountId}/reset-code/revocation")
  ResponseEntity<?> revokeResetCode(@PathVariable UUID accountId, HttpServletRequest request) {
    return resetCodes.revoke(accountId, request);
  }

  /**
   * Body of {@code lockAccount} (data-model.md: Validierungsregeln, accounts.lock.note): 1 to 200
   * characters of letters, digits, space and {@code .,-/()}; unknown fields are refused.
   *
   * @param note the note of the administrator
   */
  record LockRequest(
      @NotNull @Size(min = 1, max = 200) @Pattern(regexp = "[\\p{L}0-9 .,\\-/()]+") String note) {}
}
