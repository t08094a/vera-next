package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of a change of the rule for the termination by the acquirer (042 contracts/api.md:
 * AcquirerTerminationRulesChange).
 *
 * @param version the version read before
 * @param periods the entries
 */
public record AcquirerTerminationRulesInput(
    @Nullable Long version, @Nullable List<@Nullable PeriodInput> periods) {

  /**
   * Input of one entry.
   *
   * @param validFrom first day as {@code yyyy-MM-dd}
   * @param months months the acquirer has to terminate
   */
  public record PeriodInput(@Nullable String validFrom, @Nullable Integer months) {}
}
