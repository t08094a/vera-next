package de.vera.next.organisation.internal;

import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.SingleItemRules;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * The rules for single items from the stored periods or the default (019 FR-011, FR-014). Every
 * call reads the database, so that a change applies at once on all instances.
 */
@Service
class SingleItemRulesService implements SingleItemRules {

  /** Time zone of the day on which a version applies. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final OrganisationStore store;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the stored rules
   * @param clock time source
   */
  SingleItemRulesService(OrganisationStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  @Override
  public Optional<SingleItemRuleValues> validOn(LocalDate day) {
    return SingleItemRulesPeriod.on(store.singleItemRules().periods(), day);
  }

  @Override
  public SingleItemRuleValues today() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    return validOn(today)
        .orElseThrow(() -> new IllegalStateException("No rules for single items today"));
  }
}
