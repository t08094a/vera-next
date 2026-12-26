/**
 * Dialog of an exclusion for non-payment (US5, FR-069, FR-072, contracts/ui.md: Formulare).
 *
 * First the day of the notice is entered and checked by the server. Then the confirmation names
 * mandate number, policyholder and the consequences; "Abbrechen" is the default and the Enter key
 * cancels. Only the explicitly labelled button excludes.
 */
import { useId, useState } from 'react';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { isIsoDate, previewTermination, problemText, terminate } from './terminationApi';
import { policyholderName } from './policyholderName';

/** Consequences of an exclusion (FR-072). */
export const EXCLUSION_CONSEQUENCES = [
  'Das Mandat wird sofort und endgültig archiviert.',
  'Es kann danach weder geändert noch kann der Ausschluss zurückgenommen werden.',
  'Eine Korrektur ist nur durch eine Neuanlage mit neuer Mandatsnummer möglich.',
] as const;

/** Properties of the dialog. */
export interface ExclusionDialogProps {
  /** The mandate to exclude. */
  readonly mandate: Mandate;
  /**
   * Called with the mandate after the exclusion.
   *
   * @param mandate the excluded mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * The exclusion dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function ExclusionDialog(props: ExclusionDialogProps): React.JSX.Element {
  const { mandate, onDone, onCancel } = props;
  const titleId = useId();
  const dayId = useId();
  const [endsOn, setEndsOn] = useState('');
  const [checkedDay, setCheckedDay] = useState<string | undefined>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /** Lets the server check the day, then asks for the confirmation. */
  async function check(): Promise<void> {
    setProblem(undefined);
    try {
      const preview = await previewTermination(mandate, 'NON_PAYMENT', { endsOn });
      setCheckedDay(preview.endsOn);
    } catch (error: unknown) {
      setProblem(problemText(error));
    }
  }

  /** Records the exclusion after the deliberate confirmation. */
  async function confirm(): Promise<void> {
    if (sending) {
      return;
    }
    setSending(true);
    try {
      // The question always names the immediate, final archiving.
      onDone(await terminate(mandate, 'NON_PAYMENT', { endsOn, archivesImmediately: true }));
    } catch (error: unknown) {
      setCheckedDay(undefined);
      setProblem(problemText(error));
      setSending(false);
    }
  }

  if (checkedDay !== undefined) {
    return (
      <ConfirmDialog
        title={`Ausschluss wegen Nichtzahlung zum ${formatDate(checkedDay)}`}
        mandateNumber={String(mandate.mandateNumber)}
        policyholder={policyholderName(mandate.content.policyholder)}
        consequences={EXCLUSION_CONSEQUENCES}
        confirmLabel="Endgültig ausschließen"
        onConfirm={() => void confirm()}
        onCancel={onCancel}
      />
    );
  }

  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Ausschluss wegen Nichtzahlung</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
        <label htmlFor={dayId}>wirksam zum (laut Bescheid)</label>
        <input
          id={dayId}
          type="date"
          autoComplete="off"
          value={endsOn}
          onChange={(event) => {
            setEndsOn(event.target.value);
          }}
        />
        {problem !== undefined && <p role="alert">{problem}</p>}
        <div className="dialog-actions">
          <button type="button" onClick={onCancel}>
            Abbrechen
          </button>
          <button type="button" disabled={!isIsoDate(endsOn)} onClick={() => void check()}>
            Weiter
          </button>
        </div>
      </div>
    </div>
  );
}
