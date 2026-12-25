package de.vera.next.mandate.internal;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Chooses the closed version that applies on a day (020 FR-018, 027 FR-004). */
final class ApplyingVersion {

  /** By valid-from date; of several on the same day the one closed last. */
  private static final Comparator<MandateVersion> BY_START =
      Comparator.comparing(MandateVersion::validFrom).thenComparingInt(MandateVersion::number);

  /** Utility class. */
  private ApplyingVersion() {}

  /**
   * Finds the version that applies on a day; when it was closed does not matter.
   *
   * @param versions the closed versions of one mandate, in any order
   * @param day the day, in Europe/Berlin
   * @return the version with the latest valid-from date on or before the day, or empty
   */
  static Optional<MandateVersion> on(List<MandateVersion> versions, LocalDate day) {
    return versions.stream().filter(version -> !version.validFrom().isAfter(day)).max(BY_START);
  }
}
