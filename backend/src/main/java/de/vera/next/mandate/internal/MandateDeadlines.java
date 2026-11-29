package de.vera.next.mandate.internal;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;

/**
 * Deadlines of a mandate (FR-066, FR-068, FR-071, data-model.md: Zustände).
 *
 * <p>Within 480 hours after the creation a mandate can be deleted as mistaken creation and the
 * handover date can be recorded once. An objection can be recorded until the end of the 20th day
 * after the handover.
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
   * Decrypts nothing; adds the deadlines valid now.
   *
   * @param document the stored mandate
   * @param stored its decrypted content
   * @param now the current time
   * @return the view
   */
  static MandateView view(MandateDocument document, StoredContent stored, Instant now) {
    boolean active = document.status() == MandateStatus.ACTIVE;
    Instant creationPeriodEnd = document.createdAt().plus(AFTER_CREATION);
    boolean inCreationPeriod = active && now.isBefore(creationPeriodEnd);
    return new MandateView(
        document,
        stored,
        inCreationPeriod ? creationPeriodEnd : null,
        objectionUntil(document, now, active),
        inCreationPeriod && document.documentsHandedOverOn() == null);
  }

  /**
   * Last day of an objection, while it is possible.
   *
   * @param document the stored mandate
   * @param now the current time
   * @param active whether the mandate is active
   * @return the day, or null
   */
  private static @Nullable LocalDate objectionUntil(
      MandateDocument document, Instant now, boolean active) {
    LocalDate handover = document.documentsHandedOverOn();
    if (!active || handover == null) {
      return null;
    }
    LocalDate lastDay = handover.plusDays(OBJECTION_DAYS);
    return LocalDate.ofInstant(now, BERLIN).isAfter(lastDay) ? null : lastDay;
  }
}
