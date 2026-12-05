package de.vera.next.identity.internal.administration;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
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

  /**
   * Creates the controller.
   *
   * @param overview the overview of accounts
   */
  AccountAdministrationController(AccountOverviewService overview) {
    this.overview = overview;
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
}
