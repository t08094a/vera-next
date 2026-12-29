/**
 * Hint on the mandate page that the insured sums are to be reviewed (040 FR-006, FR-007, FR-009;
 * contracts/ui.md): why, and the two ways to finish the review.
 */
import { useEffect, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { SumReviewDialog } from './SumReviewDialog';
import { getSumReview, PRICE_SOURCE, reasonTexts, type SumReview } from './sumReviewApi';
import { openVersion, versionProblemText } from './versionsApi';

/** Properties of {@link SumReviewHint}. */
export interface SumReviewHintProps {
  /** The mandate; neither archived nor reduced. */
  readonly mandate: Mandate;
  /**
   * Called with the mandate after a step.
   *
   * @param mandate the mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/**
 * The hint. It loads its state again when a version was opened, closed or discarded, the mandate was
 * terminated or the review was confirmed, not with every other change of the mandate.
 *
 * @param props the properties
 * @returns the hint; empty if there is nothing to say
 */
export function SumReviewHint(props: SumReviewHintProps): React.JSX.Element {
  const { mandate, onChanged } = props;
  const [review, setReview] = useState<SumReview | 'failed' | undefined>(undefined);
  const [confirmations, setConfirmations] = useState(0);
  const { id } = mandate;
  const open = mandate.openVersion?.number;
  const closed = mandate.lastVersion?.number;
  const ends = mandate.termination?.endsOn;

  useEffect(() => {
    let current = true;
    getSumReview(id).then(
      (loaded) => {
        if (current) {
          setReview(loaded);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setReview('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id, open, closed, ends, confirmations]);

  const state = typeof review === 'object' ? review : undefined;
  return (
    <>
      {confirmations > 0 && state?.deferredOn !== null && (
        <p role="status" className="success">
          Die Überprüfung ist festgehalten.
        </p>
      )}
      {review === 'failed' && (
        <p role="alert">
          Ob die Versicherungssummen zu überprüfen sind, konnte nicht geladen werden.
        </p>
      )}
      {state !== undefined && !state.due && state.deferredOn !== null && (
        <p className="hint">
          Versicherungssummen zuletzt überprüft am {formatDate(state.deferredOn)}, keine Änderung.
        </p>
      )}
      {state?.due === true && (
        <DueHint
          mandate={mandate}
          review={state}
          onVersion={onChanged}
          onConfirmed={(reviewed) => {
            // Until the new state is loaded nothing may offer the same step again.
            setReview(undefined);
            setConfirmations((count) => count + 1);
            onChanged(reviewed);
          }}
        />
      )}
    </>
  );
}

/**
 * The hint of a due review.
 *
 * @param props the properties
 * @param props.mandate the mandate
 * @param props.review the state of its review
 * @param props.onVersion called with the mandate after a version was opened
 * @param props.onConfirmed called with the mandate after the confirmation
 * @returns the hint
 */
function DueHint(props: {
  readonly mandate: Mandate;
  readonly review: SumReview;
  readonly onVersion: (mandate: Mandate) => void;
  readonly onConfirmed: (mandate: Mandate) => void;
}): React.JSX.Element {
  const { mandate, review, onVersion, onConfirmed } = props;
  const [asking, setAsking] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);

  /** Opens a new version, in which the sums can be changed. */
  async function startVersion(): Promise<void> {
    setBusy(true);
    setProblem(undefined);
    try {
      onVersion(await openVersion(mandate));
    } catch (error: unknown) {
      setProblem(versionProblemText(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section aria-label="Versicherungssummen überprüfen" className="box">
      <h2>Versicherungssummen überprüfen</h2>
      {review.lastReviewedOn !== null && (
        <p>Zuletzt überprüft am {formatDate(review.lastReviewedOn)}.</p>
      )}
      <ul>
        {reasonTexts(review.reasons).map((text) => (
          <li key={text}>{text}</li>
        ))}
      </ul>
      {review.reasons.harvestValue !== null && <p className="hint">{PRICE_SOURCE}</p>}
      {problem !== undefined && <p role="alert">{problem}</p>}
      {review.openVersion !== null ? (
        <p>
          Version {review.openVersion} ist in Bearbeitung. Mit ihrem Abschluss ist die Überprüfung
          erledigt.
        </p>
      ) : (
        <div className="actions">
          <button type="button" disabled={busy} onClick={() => void startVersion()}>
            Neue Version anlegen
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => {
              setAsking(true);
            }}
          >
            Überprüft, keine Änderung
          </button>
        </div>
      )}
      {asking && (
        <SumReviewDialog
          mandate={mandate}
          yearsAfterReview={review.yearsAfterReview}
          onDone={(reviewed) => {
            setAsking(false);
            onConfirmed(reviewed);
          }}
          onCancel={() => {
            setAsking(false);
          }}
        />
      )}
    </section>
  );
}
