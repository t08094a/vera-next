package de.vera.next.mandate;

import java.time.LocalDate;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Reading of the running mandates for the collection of the yearly contribution, only for the
 * module {@code contribution} (009 FR-014, FR-016; research R6; 027 FR-020).
 *
 * <p>Decrypts in {@code mandate} and hands out only the fields the collection needs. A mandate ran
 * on a day if a closed version applied on it, its insurance started on or before the day and its
 * contract does not end before the day; it counts even if it was archived since. Restricted,
 * reduced and deleted mandates never count. Archived mandates may be read here only to collect for
 * a day on which their contract still ran (027 FR-020).
 */
public interface ContributionMandates {

  /**
   * Hands the mandates that ran on a day to a sink, ordered by mandate number. A mandate that
   * cannot be read ends the reading with an exception, so no collection is ever incomplete without
   * notice (027 FR-022).
   *
   * @param referenceDate the day whose state counts (Europe/Berlin)
   * @param cutoff the cutoff for reductions whose total is wanted too, or {@code null}
   * @param sink receives each mandate
   */
  void forEachRunning(
      LocalDate referenceDate, @Nullable LocalDate cutoff, Consumer<RunningMandate> sink);
}
