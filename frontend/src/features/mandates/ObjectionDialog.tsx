/**
 * Objection of the policyholder (US7, FR-067, FR-068, FR-072; contracts/ui.md: Formulare).
 *
 * First the receipt is entered, then the confirmation names mandate number, policyholder, the
 * deadline and the consequences. Only the explicitly labelled button records the objection and
 * deletes the mandate.
 */
import { useId, useState } from 'react';
import { ApiProblem, apiRequest } from '../../shared/api/client';
import { formatDate } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { DELETION_CONSEQUENCES } from './DeletionDialog';
import type { Mandate } from './mandateFormValues';
import { isIsoDate, problemText } from './terminationApi';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface ObjectionDialogProps {
  /** The mandate the objection refers to. */
  readonly mandate: Mandate;
  /** Called after the objection. */
  readonly onDone: () => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * The objection dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function ObjectionDialog(props: ObjectionDialogProps): React.JSX.Element {
  const { mandate } = props;
  const titleId = useId();
  const dayId = useId();
  const [receivedOn, setReceivedOn] = useState('');
  const [asking, setAsking] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /** Records the objection after the deliberate confirmation. */
  async function confirm(): Promise<void> {
    if (sending) {
      return;
    }
    setSending(true);
    try {
      await apiRequest('POST', `/api/mandates/${encodeURIComponent(mandate.id)}/objection`, {
        version: mandate.version,
        confirmed: true,
        receivedOn,
      });
      props.onDone();
    } catch (error: unknown) {
      setAsking(false);
      setSending(false);
      setProblem(
        error instanceof ApiProblem && error.fieldErrors.length > 0
          ? 'Das Eingangsdatum muss zwischen der Aushändigung und dem 14. Tag danach liegen und darf nicht in der Zukunft liegen.'
          : problemText(error),
      );
    }
  }

  const until = mandate.objectionPossibleUntil;
  if (asking) {
    return (
      <ConfirmDialog
        title={`Widerspruch mit Eingang am ${formatDate(receivedOn)}`}
        mandateNumber={String(mandate.mandateNumber)}
        policyholder={policyholderName(mandate.content.policyholder)}
        consequences={[
          ...(until === null || until === undefined
            ? []
            : [`Ein Widerspruch kann bis ${formatDate(until)} erfasst werden.`]),
          ...DELETION_CONSEQUENCES,
        ]}
        confirmLabel="Widerspruch erfassen und löschen"
        onConfirm={() => void confirm()}
        onCancel={props.onCancel}
      />
    );
  }
  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Widerspruch erfassen</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
        <label htmlFor={dayId}>Eingang des Widerspruchs</label>
        <input
          id={dayId}
          type="date"
          autoComplete="off"
          aria-describedby={`${dayId}-hint`}
          value={receivedOn}
          onChange={(event) => {
            setReceivedOn(event.target.value);
          }}
        />
        <p id={`${dayId}-hint`} className="hint">
          frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle
        </p>
        {problem !== undefined && <p role="alert">{problem}</p>}
        <div className="dialog-actions">
          <button type="button" onClick={props.onCancel}>
            Abbrechen
          </button>
          <button
            type="button"
            disabled={!isIsoDate(receivedOn)}
            onClick={() => {
              setAsking(true);
            }}
          >
            Weiter
          </button>
        </div>
      </div>
    </div>
  );
}
