package de.vera.next.mandate;

import java.time.LocalDate;
import java.util.function.Consumer;

/**
 * Reading of the running mandates for the collection of the yearly contribution, only for the
 * module {@code contribution} (009 FR-014, FR-016; research R6).
 *
 * <p>Decrypts in {@code mandate} and hands out only the fields the collection needs. A mandate runs
 * on a day if its effective status is active (not archived, restricted, reduced or deleted), its
 * insurance started on or before the day and its contract does not end before the day.
 */
public interface ContributionMandates {

  /**
   * Hands the mandates running on a day to a sink, ordered by mandate number.
   *
   * @param day the day of creation (Europe/Berlin)
   * @param sink receives each mandate
   */
  void forEachRunning(LocalDate day, Consumer<RunningMandate> sink);
}
