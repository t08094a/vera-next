package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.Termination;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Termination of a mandate (contracts/openapi.yaml: Termination).
 *
 * @param receivedOn receipt of the termination; missing for an exclusion
 * @param kind {@code ORDINARY}, {@code DEATH} or {@code NON_PAYMENT}
 * @param endsOn end of the contract
 */
public record TerminationResponse(@Nullable LocalDate receivedOn, String kind, LocalDate endsOn) {

  /**
   * Builds the answer.
   *
   * @param termination the termination, or null
   * @return the answer, or null
   */
  static @Nullable TerminationResponse of(@Nullable Termination termination) {
    if (termination == null) {
      return null;
    }
    return new TerminationResponse(
        termination.receivedOn(), termination.kind().name(), termination.endsOn());
  }
}
