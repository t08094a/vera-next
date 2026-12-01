package de.vera.next.identity.internal.invitation;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of invitation codes (002 contracts/openapi.yaml, tag admin; US1).
 *
 * <p>Only translates between HTTP and {@link InvitationService}; the filter chain allows them only
 * to approved administrators with both factors (research R7).
 */
@RestController
@RequestMapping("/api/admin/invitations")
class InvitationController {

  private final InvitationService invitations;

  /**
   * Creates the controller.
   *
   * @param invitations the service
   */
  InvitationController(InvitationService invitations) {
    this.invitations = invitations;
  }

  /**
   * Operation {@code listOpenInvitations}.
   *
   * @return the open codes without values
   */
  @GetMapping
  List<Map<String, Object>> list() {
    return invitations.listOpen();
  }

  /**
   * Operation {@code createInvitation}.
   *
   * @param body the note
   * @param request the request
   * @return 201 with the code, or a problem
   */
  @PostMapping
  ResponseEntity<Map<String, Object>> create(
      @Valid @RequestBody CreateRequest body, HttpServletRequest request) {
    return invitations.create(body.note(), request);
  }

  /**
   * Operation {@code revokeInvitation}.
   *
   * @param invitationId the ID of the code
   * @param request the request
   * @return 204
   */
  @PostMapping("/{invitationId}/revocation")
  ResponseEntity<Void> revoke(@PathVariable UUID invitationId, HttpServletRequest request) {
    invitations.revoke(invitationId, request);
    return ResponseEntity.noContent().build();
  }

  /**
   * Body of {@code createInvitation} (002 data-model.md: Validierungsregeln {@code note},
   * invitations.note): 1 to 60 characters of letters, digits, space and {@code .,-/()}.
   *
   * @param note the note of the administrator
   */
  record CreateRequest(
      @NotNull @Size(min = 1, max = 60) @Pattern(regexp = "[\\p{L}0-9 .,\\-/()]+") String note) {}
}
