package de.vera.next.mandate;

import java.time.LocalDate;
import java.util.List;

/**
 * Cutoffs for reductions of the fiscal years, for the hint when a version is closed (027 FR-013;
 * research R5).
 *
 * <p>The module {@code contribution} implements this port, because it owns the settings and already
 * depends on {@code mandate}. Without an implementation (only in module tests of {@code mandate})
 * there are none.
 */
public interface ContributionCutoffs {

  /**
   * Returns the cutoffs of all fiscal years that share a day with a range.
   *
   * @param first first day of the range
   * @param last last day of the range
   * @return one entry per fiscal year that has a cutoff, oldest first
   */
  List<Cutoff> between(LocalDate first, LocalDate last);

  /**
   * The cutoff of one fiscal year.
   *
   * @param fiscalYear name of the year, for example {@code 2026} or {@code 2026/27}
   * @param start first day of the year
   * @param end last day of the year
   * @param date the last day on which a reduction still lowers the contribution of the year
   */
  record Cutoff(String fiscalYear, LocalDate start, LocalDate end, LocalDate date) {}
}
