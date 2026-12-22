package de.vera.next.organisation.internal;

import de.vera.next.organisation.VersionRules;
import org.springframework.stereotype.Service;

/** Reads the rules for versions from the check limits (020 FR-019, research R10). */
@Service
class VersionRulesService implements VersionRules {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored settings
   */
  VersionRulesService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public int validFromMaxMonths() {
    return store.sumLimits().versionValidFromMonths();
  }

  @Override
  public java.math.BigDecimal tractorValueLimit() {
    return new java.math.BigDecimal(store.sumLimits().tractorValueLimit());
  }
}
