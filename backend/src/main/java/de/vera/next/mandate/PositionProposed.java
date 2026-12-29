package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.time.Instant;

/**
 * A trusted person proposes a position as template for everybody (048 FR-001). Published
 * synchronously in the transaction that stores the position; a listener that refuses the proposal
 * keeps the position from being stored too. {@link #toString()} names no values.
 *
 * @param proposedBy the trusted person
 * @param mandateId the mandate
 * @param positionId the position, without a template of its own
 * @param template the checked properties; neither amounts nor remarks (FR-002)
 * @param proposedAt when it was proposed
 */
public record PositionProposed(
    UserId proposedBy,
    String mandateId,
    String positionId,
    TemplateProperties template,
    Instant proposedAt) {

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "PositionProposed[redacted]";
  }
}
