package de.vera.next.mandate.internal;

import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A decrypted mandate with the deadlines the interface needs (contracts/openapi.yaml: Mandate).
 *
 * @param document the stored mandate
 * @param stored the decrypted content and totals
 * @param status the effective status (FR-065)
 * @param deletableUntil end of the deletion as mistaken creation, while possible (FR-066)
 * @param objectionPossibleUntil last day to record an objection, while possible (FR-068)
 * @param documentsHandoverEditable whether the handover date may still be recorded (FR-071)
 * @param asOf the time the deadlines are computed for
 */
public record MandateView(
    MandateDocument document,
    StoredContent stored,
    MandateStatus status,
    @Nullable Instant deletableUntil,
    @Nullable LocalDate objectionPossibleUntil,
    boolean documentsHandoverEditable,
    Instant asOf) {

  /**
   * Hides the content.
   *
   * @return the mandate ID only
   */
  @Override
  public String toString() {
    return "MandateView[id=" + document.id() + "]";
  }
}
