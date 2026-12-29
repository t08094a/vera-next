package de.vera.next.organisation.internal;

import de.vera.next.organisation.SumReviewRule;
import de.vera.next.organisation.SumReviewRules;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * The rule for the review of the insured sums from the stored entries or the default (040 FR-010).
 * Every call reads the database, so that a change applies at once on all instances.
 */
@Service
class SumReviewRulesService implements SumReviewRules {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored rule
   */
  SumReviewRulesService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public SumReviewRule on(LocalDate day) {
    return SumReviewRulesPeriod.ruleOn(store.sumReviewRules().periods(), day);
  }
}
