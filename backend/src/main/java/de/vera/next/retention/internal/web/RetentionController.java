package de.vera.next.retention.internal.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
  private final DeletionHolds holds;

  /**
   * Creates the controller.
   *
   * @param administration the retention administration
   * @param holds the deletion holds
   */
  RetentionController(RetentionAdministration administration, DeletionHolds holds) {
    this.administration = administration;
    this.holds = holds;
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

  /**
   * {@code confirmRestoreHolds}: confirms after a restore that the holds are current (FR-016).
   *
   * @param request the request
   * @return 200 with the state, or a problem
   */
  @PostMapping("/restore/confirmation")
  ResponseEntity<?> confirmHolds(HttpServletRequest request) {
    return administration.confirmHolds(request);
  }

  /**
   * {@code setDeletionHold}: sets a hold for the instance or a mandate number (FR-011, FR-011a).
   *
   * @param input the body
   * @param request the request
   * @return 201 with the hold, or a problem
   */
  @PostMapping("/holds")
  ResponseEntity<?> setHold(@RequestBody HoldInput input, HttpServletRequest request) {
    return holds.set(input, request);
  }

  /**
   * {@code requestHoldLift}: requests the lifting of a hold (FR-011).
   *
   * @param holdId {@code INSTANCE} or {@code M-<number>}
   * @param request the request
   * @return 200 with the hold, or a problem
   */
  @PostMapping("/holds/{holdId}/lift")
  ResponseEntity<?> requestLift(@PathVariable String holdId, HttpServletRequest request) {
    return holds.requestLift(holdId, request);
  }

  /**
   * {@code revokeHoldLift}: revokes a requested lifting (FR-011, US2 scenario 8).
   *
   * @param holdId {@code INSTANCE} or {@code M-<number>}
   * @param request the request
   * @return 200 with the hold, or a problem
   */
  @DeleteMapping("/holds/{holdId}/lift")
  ResponseEntity<?> revokeLift(@PathVariable String holdId, HttpServletRequest request) {
    return holds.revokeLift(holdId, request);
  }
}
