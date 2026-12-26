/**
 * Dialog of a revocation (030 FR-001 to FR-003, FR-012; contracts/ui.md: Dialoge). Without receipt
 * there is no revocation; its letter is voluntary.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { ApiProblem } from '../../shared/api/client';
import { LetterField, useLetterChoice } from './LetterField';
import { withLetter, type Recorded } from './lettersApi';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import { isIsoDate, revocationProblemText, revokeTermination } from './terminationApi';

/** Properties of the dialog. */
export interface RevocationDialogProps {
  /** The terminated mandate. */
  readonly mandate: Mandate;
  /**
   * Called after the revocation, also if only its letter failed.
   *
   * @param recorded the mandate and what went wrong with the letter
   */
  readonly onDone: (recorded: Recorded) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/** Why the revocation was refused. */
interface Failure {
  /** The German message. */
  readonly text: string;
  /** Whether the receipt is wrong; other reasons concern the mandate. */
  readonly atReceipt: boolean;
}

/**
 * The revocation dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function RevocationDialog(props: RevocationDialogProps): React.JSX.Element {
  const { mandate, onDone, onCancel } = props;
  const titleId = useId();
  const receiptId = useId();
  const receipt = useRef<HTMLInputElement>(null);
  const [receivedOn, setReceivedOn] = useState('');
  const [failure, setFailure] = useState<Failure | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const letter = useLetterChoice();

  useEffect(() => {
    receipt.current?.focus();
  }, []);

  /** Records the revocation, then stores its letter. */
  async function confirm(): Promise<void> {
    if (!isIsoDate(receivedOn)) {
      setFailure({ text: 'Bitte das Eingangsdatum angeben.', atReceipt: true });
      receipt.current?.focus();
      return;
    }
    setSending(true);
    setFailure(undefined);
    try {
      const revoked = await revokeTermination(mandate, receivedOn);
      const number = mandate.termination?.number ?? 0;
      onDone(await withLetter(revoked, { number, kind: 'revocation' }, letter.content));
    } catch (error: unknown) {
      setFailure({
        text: revocationProblemText(error),
        atReceipt: error instanceof ApiProblem && error.fieldErrors.length > 0,
      });
      setSending(false);
    }
  }

  const wrongReceipt = failure?.atReceipt === true;
  return (
    <div className="dialog-backdrop">
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="dialog"
        onKeyDown={(event) => {
          if (event.key === 'Escape') {
            event.stopPropagation();
            // While sending, cancelling would only hide what is recorded anyway.
            if (!sending) {
              onCancel();
            }
          }
        }}
      >
        <h2 id={titleId}>Kündigung zurücknehmen</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
        <p>Eine Rücknahme gilt nur schriftlich.</p>
        <p>Das Vertragsende entfällt; das Mandat bleibt aktiv.</p>
        <label htmlFor={receiptId}>Eingang der Rücknahme</label>
        <input
          id={receiptId}
          ref={receipt}
          type="date"
          autoComplete="off"
          required
          aria-invalid={wrongReceipt}
          aria-describedby={
            wrongReceipt ? `${receiptId}-problem ${receiptId}-hint` : `${receiptId}-hint`
          }
          value={receivedOn}
          onChange={(event) => {
            setReceivedOn(event.target.value);
          }}
        />
        <p id={`${receiptId}-hint`} className="hint">
          frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle
        </p>
        {failure !== undefined && (
          <p id={`${receiptId}-problem`} role="alert">
            {failure.text}
          </p>
        )}
        <LetterField kind="revocation" voluntary choice={letter} disabled={sending} />
        {sending && <p role="status">Wird gespeichert …</p>}
        <div className="dialog-actions">
          <button type="button" disabled={sending} onClick={onCancel}>
            Abbrechen
          </button>
          <button type="button" disabled={sending || letter.busy} onClick={() => void confirm()}>
            Kündigung zurücknehmen
          </button>
        </div>
      </div>
    </div>
  );
}
