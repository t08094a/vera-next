package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.PastTermination;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * Earlier termination, revoked or replaced by an exclusion (contracts/openapi.yaml:
 * PastTermination; 030 FR-004).
 *
 * @param number the number among all terminations of the mandate, from 1
 * @param kind {@code ORDINARY}, {@code ACQUIRER_IMMEDIATE} or {@code ACQUIRER_YEAR_END}
 * @param receivedOn receipt of the termination
 * @param endsOn the former end of the contract
 * @param letter the letter of the termination, if stored
 * @param end {@code REVOKED} or {@code EXCLUDED}
 * @param revokedOn receipt of the revocation; only for {@code REVOKED}
 * @param revocationLetter the letter of the revocation, if stored
 */
public record PastTerminationResponse(
    int number,
    String kind,
    @Nullable LocalDate receivedOn,
    LocalDate endsOn,
    @Nullable LetterResponse letter,
    String end,
    @Nullable LocalDate revokedOn,
    @Nullable LetterResponse revocationLetter) {

  /**
   * Builds the answers.
   *
   * @param view the mandate
   * @return the earlier terminations, the oldest first
   */
  static List<PastTerminationResponse> of(MandateView view) {
    List<PastTermination> past = view.document().pastTerminations();
    return IntStream.range(0, past.size())
        .mapToObj(index -> of(index + 1, past.get(index), view))
        .toList();
  }

  /**
   * Builds one answer.
   *
   * @param number the number
   * @param past the earlier termination
   * @param view the mandate
   * @return the answer
   */
  private static PastTerminationResponse of(int number, PastTermination past, MandateView view) {
    return new PastTerminationResponse(
        number,
        past.termination().kind().name(),
        past.termination().receivedOn(),
        past.termination().endsOn(),
        LetterResponse.of(past.termination().letter(), view.asOf()),
        past.end().name(),
        past.revokedOn(),
        LetterResponse.of(past.revocationLetter(), view.asOf()));
  }
}
