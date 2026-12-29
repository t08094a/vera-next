package de.vera.next.organisation.internal;

import de.vera.next.organisation.AcquirerTerminationRules;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * The period for the termination by the acquirer from the stored entries or the default (042
 * FR-018). Every call reads the database, so that a change applies at once on all instances.
 */
@Service
class AcquirerTerminationRulesService implements AcquirerTerminationRules {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored rule
   */
  AcquirerTerminationRulesService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public int months(LocalDate periodStart) {
    return AcquirerTerminationRulesPeriod.monthsOn(
        store.acquirerTerminationRules().periods(), periodStart);
  }
}
