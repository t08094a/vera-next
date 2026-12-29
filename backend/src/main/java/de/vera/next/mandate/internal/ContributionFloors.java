package de.vera.next.mandate.internal;

import de.vera.next.mandate.ContributionCutoffs;
import de.vera.next.mandate.ContributionCutoffs.Cutoff;
import de.vera.next.organisation.VersionRules;
import de.vera.next.shared.StateConflictException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Totals at the cutoffs for reductions, for the hint in the dialog that closes a version (027
 * FR-013 to FR-015; data-model.md: ContributionFloor). The dialog compares them with the entered
 * valid-from date; nothing here prevents closing.
 */
@Service
public class ContributionFloors {

  private final MandateService mandates;
  private final MandateVersions versions;
  private final VersionRules rules;
  private final ContributionCutoffs cutoffs;

  /**
   * Creates the service.
   *
   * @param mandates the mandates, for the check of the owner and the record of the read
   * @param versions the closed versions
   * @param rules the limit of the valid-from date (020 FR-019)
   * @param cutoffs the cutoffs of the settings; none without the module {@code contribution}
   */
  ContributionFloors(
      MandateService mandates,
      MandateVersions versions,
      VersionRules rules,
      ObjectProvider<ContributionCutoffs> cutoffs) {
    this.mandates = mandates;
    this.versions = versions;
    this.rules = rules;
    this.cutoffs = cutoffs.getIfAvailable(() -> (first, last) -> List.of());
  }

  /**
   * Returns the totals at the cutoffs of all fiscal years the valid-from date of the open version
   * may fall into; the read is recorded before.
   *
   * @param id the mandate
   * @return one entry per fiscal year with a cutoff, oldest first
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code VERSION_NOT_OPEN}
   */
  public List<Floor> of(String id) {
    MandateDocument mandate = mandates.readOwn(id).document();
    if (mandate.openVersion() == null) {
      throw new StateConflictException("VERSION_NOT_OPEN");
    }
    LocalDate today = versions.today();
    return between(mandate, today, today.plusMonths(rules.validFromMaxMonths()));
  }

  /**
   * Returns the totals at the cutoffs of all fiscal years a valid-from date may fall into.
   *
   * @param mandate the mandate, already read by its owner
   * @param first the earliest valid-from date
   * @param last the latest valid-from date
   * @return one entry per fiscal year with a cutoff, oldest first
   */
  List<Floor> between(MandateDocument mandate, LocalDate first, LocalDate last) {
    List<Cutoff> years = cutoffs.between(first, last);
    Map<LocalDate, BigDecimal> totals =
        versions.totalsOn(mandate, years.stream().map(Cutoff::date).toList());
    return years.stream().map(year -> new Floor(year, totals.get(year.date()))).toList();
  }

  /**
   * The total at the cutoff of one fiscal year.
   *
   * @param year the fiscal year with its cutoff
   * @param sumAtCutoff the total of the closed version that applies there, or {@code null} if none
   *     does
   */
  public record Floor(Cutoff year, @Nullable BigDecimal sumAtCutoff) {

    /**
     * Hides the total.
     *
     * @return the fiscal year only
     */
    @Override
    public String toString() {
      return "Floor[" + year.fiscalYear() + "]";
    }
  }
}
