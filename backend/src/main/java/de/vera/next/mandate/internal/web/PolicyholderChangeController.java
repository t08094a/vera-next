package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.PolicyholderChangeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the change of the policyholder (042 contracts/api.md). Only translates between HTTP
 * and {@link PolicyholderChangeService}, which checks caller, ownership, version, values and
 * limits.
 */
@RestController
@RequestMapping(
    path = "/api/mandates/{mandateId}/policyholder-change",
    produces = MediaType.APPLICATION_JSON_VALUE)
class PolicyholderChangeController {

  private final PolicyholderChangeService changes;
  private final MandateResponses responses;

  /**
   * Creates the controller.
   *
   * @param changes the changes of the policyholder
   * @param responses the answers with mandate
   */
  PolicyholderChangeController(PolicyholderChangeService changes, MandateResponses responses) {
    this.changes = changes;
    this.responses = responses;
  }

  /**
   * Operation {@code changePolicyholder}: records or replaces the change of the open version.
   *
   * @param mandateId the public ID
   * @param body version, reason, days and the new policyholder
   * @return the mandate with the new policyholder
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse changePolicyholder(
      @PathVariable String mandateId, @Valid @RequestBody PolicyholderChangeInput body) {
    return responses.of(changes.change(mandateId, body.version(), body));
  }

  /**
   * Operation {@code withdrawPolicyholderChange}: the previous policyholder counts again.
   *
   * @param mandateId the public ID
   * @param body version and confirmation
   * @return the mandate with the previous policyholder
   */
  @PostMapping(path = "/withdrawal", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse withdrawPolicyholderChange(
      @PathVariable String mandateId, @Valid @RequestBody Withdrawal body) {
    return responses.of(changes.withdraw(mandateId, body.version()));
  }

  /**
   * Body of {@code withdrawPolicyholderChange}; the confirmation must be given explicitly.
   *
   * @param version the version the step is based on
   * @param confirmed must be {@code true}
   */
  record Withdrawal(@NotNull @Min(0) Long version, @NotNull @AssertTrue Boolean confirmed) {}
}
