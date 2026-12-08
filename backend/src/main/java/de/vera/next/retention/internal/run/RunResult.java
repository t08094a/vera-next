package de.vera.next.retention.internal.run;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Result of one retention run (data-model.md: retention_runs), without contents.
 *
 * @param startedAt start
 * @param finishedAt end
 * @param outcome outcome
 * @param reduced mandates whose data without retention duty were deleted
 * @param restricted restricted mandates
 * @param erased mandates deleted completely
 * @param residuesErased residues of erroneous or objected mandates removed
 * @param recordsExpired deletion records removed
 * @param holdsLifted holds removed after an effective lifting
 * @param deferredByHold due mandates deferred because of a hold
 * @param pendingRestrictions due restrictions not executed because the export is not in operation
 * @param restrictionEnabled whether restrictions were executed
 * @param errorCode name of the error, without contents, or {@code null}
 */
record RunResult(
    Instant startedAt,
    Instant finishedAt,
    Outcome outcome,
    int reduced,
    int restricted,
    int erased,
    int residuesErased,
    int recordsExpired,
    int holdsLifted,
    int deferredByHold,
    int pendingRestrictions,
    boolean restrictionEnabled,
    @Nullable String errorCode) {

  /** Outcome of a run (data-model.md: retention_runs.outcome). */
  enum Outcome {
    /** All due work done. */
    SUCCEEDED,
    /** The run failed; done work stays. */
    FAILED,
    /** Mandates wait for the approval of an administrator. */
    WAITING_FOR_APPROVAL,
    /** After a restore, deletions wait for the confirmation of the holds. */
    WAITING_FOR_HOLD_CONFIRMATION
  }
}
