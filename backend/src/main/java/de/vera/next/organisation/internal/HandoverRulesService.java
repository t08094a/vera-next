package de.vera.next.organisation.internal;

import de.vera.next.organisation.HandoverRules;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * The rule for the handover from the stored entries or the default (033 FR-010). Every call reads
 * the database, so that a change applies at once on all instances.
 */
@Service
class HandoverRulesService implements HandoverRules {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored rule
   */
  HandoverRulesService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public int maxDaysBeforeClosing(LocalDate closingDay) {
    return HandoverRulesPeriod.daysOn(store.handoverRules().periods(), closingDay);
  }
}
