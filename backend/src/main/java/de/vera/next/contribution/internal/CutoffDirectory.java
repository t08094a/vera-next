package de.vera.next.contribution.internal;

import de.vera.next.mandate.ContributionCutoffs;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Hands the cutoffs of the settings to {@code mandate} (027 FR-013; research R5); no premium rate
 * and no other setting. Reads the settings on every call, so a change applies at once.
 */
@ConditionalOnWebApplication
@Component
class CutoffDirectory implements ContributionCutoffs {

  private final ContributionStore store;

  /**
   * Creates the directory.
   *
   * @param store reading the settings
   */
  CutoffDirectory(ContributionStore store) {
    this.store = store;
  }

  @Override
  public List<Cutoff> between(LocalDate first, LocalDate last) {
    ContributionSettings settings = store.stored().settings();
    return Stream.iterate(
            FiscalYear.containing(settings.fiscalYearStart(), first),
            year -> !year.start().isAfter(last),
            year -> new FiscalYear(year.start().plusYears(1)))
        .flatMap(year ->
            settings
                .cutoffIn(year)
                .map(date -> new Cutoff(year.label(), year.start(), year.end(), date))
                .stream())
        .toList();
  }
}
