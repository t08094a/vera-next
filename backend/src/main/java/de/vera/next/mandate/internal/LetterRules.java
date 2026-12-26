package de.vera.next.mandate.internal;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * When letters of terminations can be added and removed (030 FR-013, FR-014; research R8).
 *
 * <p>Until the mandate is archived they can be added, replaced and removed freely. Afterwards only
 * a missing letter can be added, until the first deletion of the retention rules is due (31
 * December X+3), and only a letter added this way can be removed again, for 24 hours.
 */
public final class LetterRules {

  /** How long a letter added to an archived mandate can be removed again (030 FR-014). */
  static final Duration REMOVABLE = Duration.ofHours(24);

  /** Utility class. */
  private LetterRules() {}

  /**
   * Whether missing letters can be added.
   *
   * @param mandate the stored mandate
   * @param now the current time
   * @return true if so
   */
  public static boolean addable(MandateDocument mandate, Instant now) {
    return switch (EffectiveStatus.of(mandate, now)) {
      case ACTIVE -> true;
      case ARCHIVED -> addableToArchived(mandate, now);
      case DELETED -> false;
    };
  }

  /**
   * Whether missing letters can be added to an archived mandate.
   *
   * @param mandate the archived mandate
   * @param now the current time
   * @return true until 31 December X+3, unless the retention run already reduced the mandate
   */
  private static boolean addableToArchived(MandateDocument mandate, Instant now) {
    RetentionMarks marks = mandate.retention();
    Termination termination = mandate.termination();
    return (marks == null || marks.reducedAt() == null)
        && termination != null
        && !termination.endsOn().isBefore(DueDates.reduceCutoff(DueDates.today(now)));
  }

  /**
   * Until when a letter added to an archived mandate can be removed.
   *
   * @param letter the letter, or null
   * @param now the current time
   * @return the end of the period, or null if it is over or never applied
   */
  public static @Nullable Instant removableUntil(@Nullable LetterReference letter, Instant now) {
    if (letter == null || !letter.addedToArchived()) {
      return null;
    }
    Instant end = letter.storedAt().plus(REMOVABLE);
    return now.isBefore(end) ? end : null;
  }
}
