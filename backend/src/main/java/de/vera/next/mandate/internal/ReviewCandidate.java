package de.vera.next.mandate.internal;

import java.time.LocalDate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * What the check for a due review needs to know about a mandate (040 FR-001). The contents are
 * decrypted only when they are asked for (research R5).
 *
 * @param id the public ID
 * @param mandateNumber the mandate number
 * @param running whether the mandate is active and not terminated
 * @param closedOn day in Europe/Berlin on which the last version was closed, null without one
 * @param reviewedOn day of the last review without a change, null without one
 * @param openVersion number of the open version, null without one
 * @param current the content as shown on the page of the mandate
 * @param lastVersion the content of the last closed version
 */
public record ReviewCandidate(
    String id,
    int mandateNumber,
    boolean running,
    @Nullable LocalDate closedOn,
    @Nullable LocalDate reviewedOn,
    @Nullable Integer openVersion,
    Supplier<MandateContent> current,
    Supplier<MandateContent> lastVersion) {

  /**
   * The day of the last review: the later one of the closing of the last version and the last
   * review without a change (040 FR-002).
   *
   * @return the day, or null without a closed version
   */
  public @Nullable LocalDate lastReviewedOn() {
    LocalDate deferred = deferredOn();
    return deferred != null ? deferred : closedOn;
  }

  /**
   * The day of the last review without a change while it still counts (040 FR-009). Only a due
   * mandate can be deferred, so a version closed on the same day was closed afterwards.
   *
   * @return the day, or null if there is none or a version was closed since
   */
  public @Nullable LocalDate deferredOn() {
    return reviewedOn != null && closedOn != null && closedOn.isBefore(reviewedOn)
        ? reviewedOn
        : null;
  }

  /**
   * Names the mandate without content.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "ReviewCandidate[id=" + id + "]";
  }
}
