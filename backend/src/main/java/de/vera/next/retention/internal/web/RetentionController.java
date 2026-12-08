package de.vera.next.retention.internal.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the retention administration (004 contracts/openapi.yaml). The filter chain admits
 * only administrators with both factors under {@code /api/admin/**}.
 */
@RestController
@RequestMapping("/api/admin/retention")
class RetentionController {

  private final RetentionAdministration administration;

  /**
   * Creates the controller.
   *
   * @param administration the retention administration
   */
  RetentionController(RetentionAdministration administration) {
    this.administration = administration;
  }

  /**
   * {@code getRetentionOverview}: holds, open approval, state after a restore.
   *
   * @return the overview
   */
  @GetMapping
  Map<String, Object> overview() {
    return administration.overview();
  }

  /**
   * {@code approveRetentionRun}: approves the open approval (FR-005a).
   *
   * @param approvalId the approval
   * @param request the request
   * @return 200 with the approval, or a problem
   */
  @PostMapping("/approvals/{approvalId}")
  ResponseEntity<?> approve(@PathVariable String approvalId, HttpServletRequest request) {
    return administration.approve(approvalId, request);
  }
}
