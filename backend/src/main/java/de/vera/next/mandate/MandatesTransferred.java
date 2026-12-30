package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.List;

/**
 * Another trusted person became responsible for mandates (049 FR-019; research R9). Published
 * synchronously in the transaction of the transfer, so whatever a listener stores exists together
 * with the transfer or not at all.
 *
 * @param from the former trusted person
 * @param to the new trusted person, who accepted
 * @param reason why
 * @param mandates the mandates that changed hands, at least one, by number
 * @param transferredAt when they did
 */
public record MandatesTransferred(
    UserId from, UserId to, TransferReason reason, List<Mandate> mandates, Instant transferredAt) {

  /**
   * Copies the list.
   *
   * @param from the former trusted person
   * @param to the new trusted person
   * @param reason why
   * @param mandates the mandates
   * @param transferredAt when
   */
  public MandatesTransferred {
    mandates = List.copyOf(mandates);
  }

  /**
   * A mandate that changed hands.
   *
   * @param id the public ID
   * @param number the number
   */
  public record Mandate(String id, int number) {}
}
