package de.vera.next.organisation.internal;

import de.vera.next.organisation.MandateLimits;
import org.springframework.stereotype.Service;

/** Reads the limits of mandates from the check limits (024). */
@Service
class MandateLimitsService implements MandateLimits {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored settings
   */
  MandateLimitsService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public int maxPositions() {
    return store.sumLimits().maxPositions();
  }

  @Override
  public int firstMandateNumber() {
    return store.sumLimits().firstMandateNumber();
  }
}
