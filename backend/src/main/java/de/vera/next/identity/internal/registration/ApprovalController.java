package de.vera.next.identity.internal.registration;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the decision about pending accounts (002 contracts/openapi.yaml, tag admin; US3).
 *
 * <p>Only translates between HTTP and {@link ApprovalService}; the filter chain allows them only to
 * approved administrators with both factors (research R7).
 */
@RestController
@RequestMapping("/api/admin/pending-accounts")
class ApprovalController {

  private final ApprovalService approvals;

  /**
   * Creates the controller.
   *
   * @param approvals the service
   */
  ApprovalController(ApprovalService approvals) {
    this.approvals = approvals;
  }

  /**
   * Operation {@code listPendingAccounts}.
   *
   * @return the pending accounts
   */
  @GetMapping
  List<Map<String, @Nullable Object>> list() {
    return approvals.listPending();
  }

  /**
   * Operation {@code approveAccount}.
   *
   * @param accountId the account
   * @param request the request
   * @return 204 or a problem
   */
  @PostMapping("/{accountId}/approval")
  ResponseEntity<Map<String, Object>> approve(
      @PathVariable UUID accountId, HttpServletRequest request) {
    return approvals.approve(accountId, request);
  }

  /**
   * Operation {@code rejectAccount}.
   *
   * @param accountId the account
   * @param request the request
   * @return 204
   */
  @PostMapping("/{accountId}/rejection")
  ResponseEntity<Void> reject(@PathVariable UUID accountId, HttpServletRequest request) {
    approvals.reject(accountId, request);
    return ResponseEntity.noContent().build();
  }
}
