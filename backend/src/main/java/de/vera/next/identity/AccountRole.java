package de.vera.next.identity;

import de.vera.next.shared.Authorities;

/**
 * Roles of an account (002 FR-023, data-model.md: accounts.roles).
 *
 * <p>An account has at least one role and may have several. The role of an administrator alone
 * grants no access to mandate contents; mandate functions check the role of a trusted person and
 * the responsibility (001 FR-010), the notices of the office their own roles (046 FR-004).
 */
public enum AccountRole {

  /** Trusted person: manages own mandates. */
  TRUSTED_PERSON(Authorities.TRUSTED_PERSON_ROLE),

  /** Administrator: invitation codes, approval, roles. */
  ADMINISTRATOR(Authorities.ADMINISTRATOR_ROLE),

  /** Export of mandate data for a tax audit or a change of system; nothing else (005 FR-001). */
  EXPORT(Authorities.EXPORT_ROLE),

  /**
   * Creation of the SEPA direct debit file of the yearly contribution; nothing else (009 FR-001).
   */
  DIRECT_DEBIT(Authorities.DIRECT_DEBIT_ROLE),

  /**
   * „Geschäftsführer“: reads and processes the notices of the office with the insurance
   * certificates and asks the trusted persons; nothing else (046 FR-001).
   */
  OFFICE_MANAGER(Authorities.OFFICE_MANAGER_ROLE),

  /** „Schreibkraft“: reads the same notices and changes nothing (046 FR-001). */
  OFFICE_CLERK(Authorities.OFFICE_CLERK_ROLE);

  private final String authority;

  /**
   * Binds the role to its granted authority.
   *
   * @param authority the authority with prefix {@code ROLE_}
   */
  AccountRole(String authority) {
    this.authority = authority;
  }

  /**
   * Returns the granted authority of the role.
   *
   * @return the authority with prefix {@code ROLE_}
   */
  public String authority() {
    return authority;
  }
}
