package de.vera.next.mandate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What a closed version changed, for a notice to the office (046 FR-010): sums and counts, but no
 * position and no remark. {@link #toString()} names no contents.
 *
 * @param head number, names and total
 * @param validFrom from when the version applies
 * @param totalSumBefore the total of the previous version; {@code null} for version 1
 * @param sums the changed insured sums; for version 1 all above 0
 * @param positions how many positions were added, changed and removed
 * @param policyholderChanged whether the policyholder changed with this version (042)
 * @param certificate whether a document is stored for the version
 * @param termination the termination or exclusion that applies today, if any
 * @param liftedAt when the version was lifted with its termination, so it no longer counts (045
 *     FR-013); {@code null} if it counts
 */
public record ReportedVersion(
    ReportedHead head,
    LocalDate validFrom,
    @Nullable BigDecimal totalSumBefore,
    List<SumChange> sums,
    PositionCounts positions,
    boolean policyholderChanged,
    boolean certificate,
    @Nullable ReportedTermination termination,
    @Nullable Instant liftedAt) {

  /**
   * Copies the list.
   *
   * @param head the head
   * @param validFrom the day
   * @param totalSumBefore the previous total
   * @param sums the sums
   * @param positions the counts
   * @param policyholderChanged the change
   * @param certificate the document
   * @param termination the termination
   * @param liftedAt the lifting
   */
  public ReportedVersion {
    sums = List.copyOf(sums);
  }

  @Override
  public String toString() {
    return "ReportedVersion[redacted]";
  }

  /**
   * A changed insured sum.
   *
   * @param field the field name of the sum
   * @param before the amount before; {@code null} for version 1
   * @param after the amount of the version
   */
  public record SumChange(String field, @Nullable BigDecimal before, BigDecimal after) {

    @Override
    public String toString() {
      return "SumChange[" + field + "]";
    }
  }

  /**
   * Counts of changed positions.
   *
   * @param added new ones
   * @param changed changed ones
   * @param removed removed ones
   */
  public record PositionCounts(int added, int changed, int removed) {}

  /**
   * A termination or exclusion.
   *
   * @param kind the kind (contracts/openapi.yaml: TerminationKind)
   * @param receivedOn the receipt; {@code null} for an exclusion
   * @param endsOn the end of the contract
   */
  public record ReportedTermination(
      String kind, @Nullable LocalDate receivedOn, LocalDate endsOn) {}
}
