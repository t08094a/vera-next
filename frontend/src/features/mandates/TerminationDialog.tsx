/**
 * Dialog of a termination (US5, FR-027, FR-063, contracts/ui.md: Formulare).
 *
 * The receipt is the earliest one at the trusted person or at the office. "Außerordentlich wegen
 * Todesfalls" can be chosen only for a receipt from 1 October. The end of the contract comes from
 * the server before the confirmation; if the mandate would be archived at once, the dialog says so
 * and calls it final.
 */
import { useEffect, useId, useState } from 'react';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import type { TerminationKind } from './mandateStatus';
import {
  fromOctober,
  isIsoDate,
  previewTermination,
  problemText,
  terminate,
  type TerminationPreview,
} from './terminationApi';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface TerminationDialogProps {
  /** The mandate to terminate. */
  readonly mandate: Mandate;
  /**
   * Called with the mandate after the termination.
   *
   * @param mandate the terminated mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/** Preview remembered with the input it belongs to. */
interface Shown {
  readonly key: string;
  readonly preview?: TerminationPreview;
  readonly problem?: string;
}

/**
 * The termination dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function TerminationDialog(props: TerminationDialogProps): React.JSX.Element {
  const { mandate, onDone, onCancel } = props;
  const titleId = useId();
  const receiptId = useId();
  const [receivedOn, setReceivedOn] = useState('');
  const [death, setDeath] = useState(false);
  const [shown, setShown] = useState<Shown | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const deathPossible = fromOctober(receivedOn);
  const kind: TerminationKind = death && deathPossible ? 'DEATH' : 'ORDINARY';
  const key = `${kind}:${receivedOn}`;
  const current = shown?.key === key ? shown : undefined;

  useEffect(() => {
    if (!isIsoDate(receivedOn)) {
      return undefined;
    }
    let active = true;
    previewTermination(mandate, kind, { receivedOn }).then(
      (preview) => {
        if (active) {
          setShown({ key, preview });
        }
      },
      (error: unknown) => {
        if (active) {
          setShown({ key, problem: problemText(error) });
        }
      },
    );
    return () => {
      active = false;
    };
  }, [mandate, kind, receivedOn, key]);

  /** Records the termination after the confirmation. */
  async function confirm(): Promise<void> {
    setSending(true);
    setFailure(undefined);
    try {
      onDone(await terminate(mandate, kind, { receivedOn }));
    } catch (error: unknown) {
      setFailure(problemText(error));
      setSending(false);
    }
  }

  const preview = current?.preview;
  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Kündigung erfassen</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
        <label htmlFor={receiptId}>Eingang der Kündigung</label>
        <input
          id={receiptId}
          type="date"
          autoComplete="off"
          aria-describedby={`${receiptId}-hint`}
          value={receivedOn}
          onChange={(event) => {
            setReceivedOn(event.target.value);
          }}
        />
        <p id={`${receiptId}-hint`} className="hint">
          frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle
        </p>
        {deathPossible && (
          <label>
            <input
              type="checkbox"
              checked={death}
              onChange={(event) => {
                setDeath(event.target.checked);
              }}
            />
            außerordentlich wegen Todesfalls
          </label>
        )}
        {current?.problem !== undefined && <p role="alert">{current.problem}</p>}
        {preview !== undefined && (
          <p className="preview">
            Vertragsende: <strong>{formatDate(preview.endsOn)}</strong>
          </p>
        )}
        {preview?.archivesImmediately === true && (
          <p role="alert" className="warning">
            Das Vertragsende liegt in einem früheren Jahr. Das Mandat wird mit dem Erfassen sofort
            und endgültig archiviert und kann danach nicht mehr geändert werden.
          </p>
        )}
        {failure !== undefined && <p role="alert">{failure}</p>}
        <div className="dialog-actions">
          <button type="button" onClick={onCancel}>
            Abbrechen
          </button>
          <button
            type="button"
            disabled={preview === undefined || sending}
            onClick={() => void confirm()}
          >
            Kündigung erfassen
          </button>
        </div>
      </div>
    </div>
  );
}
