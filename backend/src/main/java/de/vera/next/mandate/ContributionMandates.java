package de.vera.next.mandate;

import java.util.function.Consumer;

/**
 * Reading of the running mandates for the collection of the yearly contribution, only for the
 * module {@code contribution} (009 FR-014, FR-016; research R6; 027 FR-020).
 *
 * <p>Decrypts in {@code mandate} and hands out only the fields the collection needs. A mandate ran
 * on a day if a closed version applied on it, its insurance started on or before the day and its
 * contract does not end before the day; it counts even if it was archived since. Restricted,
 * reduced and deleted mandates never count. Archived mandates may be read here only to collect for
 * a day on which their contract still ran (027 FR-020). A mandate that the acquirer of the farm
 * terminated counts for its whole last fiscal year, with its state on the last day (042 FR-015).
 */
public interface ContributionMandates {

  /**
   * Hands the mandates that ran on a day to a sink, ordered by mandate number. A mandate that
   * cannot be read ends the reading with an exception, so no collection is ever incomplete without
   * notice (027 FR-022).
   *
   * @param period the reference day, the cutoff and the fiscal year
   * @param sink receives each mandate
   */
  void forEachRunning(CollectionPeriod period, Consumer<RunningMandate> sink);
}
