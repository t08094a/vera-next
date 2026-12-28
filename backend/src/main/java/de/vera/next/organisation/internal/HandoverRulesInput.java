package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of a change of the rule for the handover (033 contracts/api.md: HandoverRulesChange).
 *
 * @param version the version read before
 * @param periods the entries
 */
public record HandoverRulesInput(
    @Nullable Long version, @Nullable List<@Nullable PeriodInput> periods) {

  /**
   * Input of one entry.
   *
   * @param validFrom first day as {@code yyyy-MM-dd}
   * @param days most days between handover and closing
   */
  public record PeriodInput(@Nullable String validFrom, @Nullable Integer days) {}
}
