package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.Termination;
import de.vera.next.mandate.internal.TerminationHistory;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Current termination of a mandate (contracts/openapi.yaml: Termination).
 *
 * @param number the number among all terminations of the mandate, from 1 (030)
 * @param receivedOn receipt of the termination; missing for an exclusion
 * @param kind {@code ORDINARY}, {@code ACQUIRER_IMMEDIATE}, {@code ACQUIRER_YEAR_END} or {@code
 *     NON_PAYMENT}
 * @param endsOn end of the contract
 * @param letter the letter of the termination, if stored (030)
 */
public record TerminationResponse(
    int number,
    @Nullable LocalDate receivedOn,
    String kind,
    LocalDate endsOn,
    @Nullable LetterResponse letter) {

  /**
   * Builds the answer.
   *
   * @param view the mandate
   * @return the answer, or null if not terminated
   */
  static @Nullable TerminationResponse of(MandateView view) {
    TerminationHistory history = TerminationHistory.of(view.document());
    Termination termination = history.current();
    if (termination == null) {
      return null;
    }
    return new TerminationResponse(
        history.currentNumber(),
        termination.receivedOn(),
        termination.kind().name(),
        termination.endsOn(),
        LetterResponse.of(termination.letter(), view.asOf()));
  }
}
