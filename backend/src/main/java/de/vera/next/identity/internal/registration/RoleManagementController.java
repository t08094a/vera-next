package de.vera.next.identity.internal.registration;

import de.vera.next.identity.AccountRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the roles of approved accounts (002 contracts/openapi.yaml, tag admin; US6).
 *
 * <p>Only translates between HTTP and {@link RoleManagementService}; the filter chain allows them
 * only to approved administrators with both factors (research R7).
 */
@RestController
@RequestMapping("/api/admin/accounts")
class RoleManagementController {

  private final RoleManagementService roles;

  /**
   * Creates the controller.
   *
   * @param roles the service
   */
  RoleManagementController(RoleManagementService roles) {
    this.roles = roles;
  }

  /**
   * Operation {@code listAccounts}.
   *
   * @return the approved accounts with their roles
   */
  @GetMapping
  List<Map<String, Object>> list() {
    return roles.listAccounts();
  }

  /**
   * Operation {@code changeRoles}.
   *
   * @param accountId the account
   * @param body the new roles
   * @param request the request
   * @return 204 or a problem
   */
  @PutMapping("/{accountId}/roles")
  ResponseEntity<Map<String, Object>> change(
      @PathVariable UUID accountId,
      @Valid @RequestBody RolesRequest body,
      HttpServletRequest request) {
    return roles.changeRoles(accountId, Set.copyOf(body.roles()), request);
  }

  /**
   * Body of {@code changeRoles} (data-model.md: accounts.roles): at least one role, each known.
   *
   * @param roles the complete new set of roles
   */
  record RolesRequest(@NotNull @Size(min = 1, max = 2) List<@NotNull AccountRole> roles) {}
}
