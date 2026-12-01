package de.vera.next.mandate.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Effective status of a mandate (FR-065, data-model.md: Zustände).
 *
 * <p>A mandate is archived if stored so, or if its contract ended in a year before the current year
 * (Europe/Berlin), even if the scheduled run has not yet stored the change. Every check and every
 * output uses this status.
 */
public final class EffectiveStatus {

  /** Time zone of the calendar year. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Utility class. */
  private EffectiveStatus() {}

  /**
   * Determines the effective status.
   *
   * @param document the stored mandate
   * @param now the current time
   * @return {@code ACTIVE}, {@code ARCHIVED} or {@code DELETED}
   */
  public static MandateStatus of(MandateDocument document, Instant now) {
    if (document.status() != MandateStatus.ACTIVE) {
      return document.status();
    }
    Termination termination = document.termination();
    if (termination != null && termination.endsOn().isBefore(firstDayOfYear(now))) {
      return MandateStatus.ARCHIVED;
    }
    return MandateStatus.ACTIVE;
  }

  /**
   * First day of the current year; contracts ending before it are archived.
   *
   * @param now the current time
   * @return 1 January of the current year in Europe/Berlin
   */
  static LocalDate firstDayOfYear(Instant now) {
    return LocalDate.ofInstant(now, BERLIN).withDayOfYear(1);
  }
}
