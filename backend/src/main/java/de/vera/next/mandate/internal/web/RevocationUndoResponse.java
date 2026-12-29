package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.AcquirerTerminations;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.PastTermination;
import de.vera.next.mandate.internal.TerminationHistory;
import de.vera.next.mandate.internal.TerminationRules;
import org.jspecify.annotations.Nullable;

/**
 * The last revocation can be undone as recorded by mistake (contracts/openapi.yaml:
 * Mandate.revocationUndo; 030 FR-008).
 *
 * @param archivesImmediately whether the mandate is archived at once by that
 */
public record RevocationUndoResponse(boolean archivesImmediately) {

  /**
   * Builds the answer.
   *
   * @param view the mandate
   * @param acquirers whether a termination by the acquirer still rests on the last change of the
   *     policyholder (042 FR-016)
   * @return the answer, or null if there is no such revocation or the mandate is archived
   */
  static @Nullable RevocationUndoResponse of(MandateView view, AcquirerTerminations acquirers) {
    PastTermination last = TerminationHistory.of(view.document()).undoableRevocation();
    if (last == null
        || view.status() != MandateStatus.ACTIVE
        || !acquirers.stillFounded(view.stored().content(), last.termination())) {
      return null;
    }
    return new RevocationUndoResponse(TerminationRules.archives(last.termination(), view.asOf()));
  }
}
