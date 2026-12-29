/**
 * Dialog of a termination (US5, FR-027, FR-063, contracts/ui.md: Formulare).
 *
 * The receipt is the earliest one at the trusted person or at the office. After a farm transfer the
 * acquirer can terminate extraordinarily within a period, at once or to the end of the year (042
 * FR-011); the choice appears only for a receipt within it. The end of the contract comes from
 * the server before the confirmation; if the mandate would be archived at once, the dialog says so
 * and calls it final. If the turn of the year makes that so only after the preview, the server
 * refuses, and the dialog shows a new preview with the warning (#139).
 */
import { useEffect, useId, useState } from 'react';
import { formatDate } from '../../shared/format/date';
import { Modal } from '../../shared/ui/Modal';
import { LetterField, useLetterChoice } from './LetterField';
import { withLetter, type Recorded } from './lettersApi';
import type { Mandate } from './mandateFormValues';
import type { TerminationKind } from './mandateStatus';
import {
  acquirerCanTerminate,
  isIsoDate,
  previewTermination,
  problemText,
  terminate,
  terminationProblemText,
  wouldArchive,
  type TerminationPreview,
} from './terminationApi';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface TerminationDialogProps {
  /** The mandate to terminate. */
  readonly mandate: Mandate;
  /**
   * Called after the termination, also if only its letter failed (030 FR-012).
   *
   * @param recorded the mandate and what went wrong with the letter
   */
  readonly onDone: (recorded: Recorded) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/** The kinds after a farm transfer with their labels (042 contracts/ui.md). */
const KINDS: readonly (readonly [TerminationKind, string])[] = [
  ['ORDINARY', 'regulär'],
  ['ACQUIRER_IMMEDIATE', 'außerordentlich durch den Erwerber, mit sofortiger Wirkung'],
  ['ACQUIRER_YEAR_END', 'außerordentlich durch den Erwerber, zum Ende des Jahres'],
];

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
  const receiptId = useId();
  const [receivedOn, setReceivedOn] = useState('');
  const [chosen, setChosen] = useState<TerminationKind>('ORDINARY');
  const [shown, setShown] = useState<Shown | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  // Counts the previews that the turn of the year made out of date.
  const [outdated, setOutdated] = useState(0);
  const letter = useLetterChoice();
  const acquirerPossible = acquirerCanTerminate(mandate, receivedOn);
  const kind: TerminationKind = acquirerPossible ? chosen : 'ORDINARY';
  const key = `${kind}:${receivedOn}:${String(outdated)}`;
  const current = shown?.key === key ? shown : undefined;
  const preview = current?.preview;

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

  /** Records the termination after the confirmation, then stores its letter. */
  async function confirm(): Promise<void> {
    setSending(true);
    setFailure(undefined);
    try {
      const archivesImmediately = preview?.archivesImmediately === true;
      const terminated = await terminate(mandate, kind, { receivedOn, archivesImmediately });
      const number = terminated.termination?.number ?? 0;
      onDone(await withLetter(terminated, { number, kind: 'termination' }, letter.content));
    } catch (error: unknown) {
      if (wouldArchive(error)) {
        setOutdated((count) => count + 1);
      }
      setFailure(terminationProblemText(error));
      setSending(false);
    }
  }

  return (
    <Modal title="Kündigung erfassen">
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
      {acquirerPossible && (
        <fieldset>
          <legend>Art der Kündigung</legend>
          {KINDS.map(([value, label]) => (
            <label key={value}>
              <input
                type="radio"
                name={`${receiptId}-kind`}
                checked={kind === value}
                onChange={() => {
                  setChosen(value);
                }}
              />
              {label}
            </label>
          ))}
        </fieldset>
      )}
      {kind !== 'ORDINARY' && (
        <p role="note" className="notice">
          Den vollen Beitrag des laufenden Jahres zahlt der bisherige Versicherungsnehmer{' '}
          {mandate.policyholderChanges.at(-1)?.previousPolicyholder}, nicht der Erwerber.
        </p>
      )}
      {current?.problem !== undefined && <p role="alert">{current.problem}</p>}
      {preview !== undefined && (
        <p className="preview">
          Vertragsende: <strong>{formatDate(preview.endsOn)}</strong>
        </p>
      )}
      <LetterField kind="termination" voluntary choice={letter} disabled={sending} />
      {preview?.archivesImmediately === true && (
        <p role="alert" className="warning">
          Das Vertragsende liegt in einem früheren Jahr. Das Mandat wird mit dem Erfassen sofort und
          endgültig archiviert und kann danach nicht mehr geändert werden.
          {letter.name !== undefined &&
            ` Das Schreiben „${letter.name}“ lässt sich danach nicht ersetzen und nur 24 Stunden lang entfernen.`}
        </p>
      )}
      {failure !== undefined && <p role="alert">{failure}</p>}
      {sending && <p role="status">Wird gespeichert …</p>}
      <div className="dialog-actions">
        <button type="button" disabled={sending} onClick={onCancel}>
          Abbrechen
        </button>
        <button
          type="button"
          // Only a termination that archives at once is final (031 FR-012).
          className={preview?.archivesImmediately === true ? 'danger' : 'primary'}
          disabled={preview === undefined || sending || letter.busy}
          onClick={() => void confirm()}
        >
          Kündigung erfassen
        </button>
      </div>
    </Modal>
  );
}
