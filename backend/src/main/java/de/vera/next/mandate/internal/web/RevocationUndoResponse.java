package de.vera.next.mandate.internal.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.vera.next.mandate.internal.AcquirerTerminations;
import de.vera.next.mandate.internal.MandateStatus;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.PastTermination;
import de.vera.next.mandate.internal.TerminationHistory;
import de.vera.next.mandate.internal.TerminationRules;
import de.vera.next.mandate.internal.ZeroVersions;
import de.vera.next.mandate.internal.ZeroVersions.Lifted;
import org.jspecify.annotations.Nullable;

/**
 * The last revocation can be undone as recorded by mistake (contracts/openapi.yaml:
 * Mandate.revocationUndo; 030 FR-008).
 *
 * @param archivesImmediately whether the mandate is archived at once by that
 * @param zeroVersion the version of 0,00 € the revocation lifted (045 FR-017), or null
 */
public record RevocationUndoResponse(
    boolean archivesImmediately,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Lifted zeroVersion) {

  /**
   * Builds the answer.
   *
   * @param view the mandate
   * @param acquirers whether a termination by the acquirer still rests on the last change of the
   *     policyholder (042 FR-016)
   * @param zeroVersions the lifted versions of 0,00 €
   * @return the answer, or null if there is no such revocation or the mandate is archived
   */
  static @Nullable RevocationUndoResponse of(
      MandateView view, AcquirerTerminations acquirers, ZeroVersions zeroVersions) {
    PastTermination last = TerminationHistory.of(view.document()).undoableRevocation();
    if (last == null
        || view.status() != MandateStatus.ACTIVE
        || !acquirers.stillFounded(view.stored().content(), last.termination())) {
      return null;
    }
    return new RevocationUndoResponse(
        TerminationRules.archives(last.termination(), view.asOf()),
        zeroVersions.lifted(view.document(), last.termination()).orElse(null));
  }
}
