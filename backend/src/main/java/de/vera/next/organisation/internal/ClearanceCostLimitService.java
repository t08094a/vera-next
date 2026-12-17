package de.vera.next.organisation.internal;

import de.vera.next.organisation.ClearanceCostLimit;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

/** The highest share of the clearance costs from the stored setting or the default (013 FR-010). */
@Service
class ClearanceCostLimitService implements ClearanceCostLimit {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored setting
   */
  ClearanceCostLimitService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public BigDecimal clearanceMaxPercent() {
    return new BigDecimal(store.sumLimits().clearanceMaxPercent());
  }
}
