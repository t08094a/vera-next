package de.vera.next.mandate.internal;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;

/**
 * Deadlines of a mandate (FR-066, FR-068, FR-071, data-model.md: Zustände).
 *
 * <p>Within 480 hours after the creation an active mandate without termination can be deleted as
 * mistaken creation, and the handover date of an active mandate can be recorded once. An objection
 * to an active mandate without termination can be recorded until the end of the 20th day after the
 * handover.
 */
final class MandateDeadlines {

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Period after the creation: 20 × 24 hours = 480 hours. */
  static final Duration AFTER_CREATION = Duration.ofDays(20);

  /** Days after the handover in which an objection is possible. */
  private static final int OBJECTION_DAYS = 20;

  /** Utility class. */
  private MandateDeadlines() {}

  /**
   * Adds the effective status and the deadlines valid now; decrypts nothing.
   *
   * @param document the stored mandate
   * @param stored its decrypted content
   * @param now the current time
   * @return the view
   */
  static MandateView view(MandateDocument document, StoredContent stored, Instant now) {
    MandateStatus status = EffectiveStatus.of(document, now);
    boolean active = status == MandateStatus.ACTIVE;
    boolean deletable = active && document.termination() == null;
    Instant creationPeriodEnd = document.createdAt().plus(AFTER_CREATION);
    boolean inCreationPeriod = now.isBefore(creationPeriodEnd);
    return new MandateView(
        document,
        stored,
        status,
        deletable && inCreationPeriod ? creationPeriodEnd : null,
        objectionUntil(document, now, deletable),
        active && inCreationPeriod && document.documentsHandedOverOn() == null,
        now);
  }

  /**
   * Last day of an objection, while it is possible.
   *
   * @param document the stored mandate
   * @param now the current time
   * @param deletable whether the mandate is active and not terminated
   * @return the day, or null
   */
  private static @Nullable LocalDate objectionUntil(
      MandateDocument document, Instant now, boolean deletable) {
    LocalDate handover = document.documentsHandedOverOn();
    if (!deletable || handover == null) {
      return null;
    }
    LocalDate lastDay = handover.plusDays(OBJECTION_DAYS);
    return LocalDate.ofInstant(now, BERLIN).isAfter(lastDay) ? null : lastDay;
  }
}
