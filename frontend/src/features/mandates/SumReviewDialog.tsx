/**
 * Dialog „Überprüft, keine Änderung“ (040 FR-007; contracts/ui.md).
 *
 * It names what the confirmation means and asks for a note. The note stays in this dialog and never
 * gets into the storage of the browser (FR-014).
 */
import { useId, useRef, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { Modal } from '../../shared/ui/Modal';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import {
  checkNote,
  confirmSumReview,
  refusedNote,
  sumReviewProblem,
  yearsText,
} from './sumReviewApi';

/** Properties of the dialog. */
export interface SumReviewDialogProps {
  /** The mandate whose review is due. */
  readonly mandate: Mandate;
  /** Years until VERA reminds again. */
  readonly yearsAfterReview: number;
  /**
   * Called with the mandate after the confirmation.
   *
   * @param mandate the mandate with its new version
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function SumReviewDialog(props: SumReviewDialogProps): React.JSX.Element {
  const { mandate, yearsAfterReview, onDone, onCancel } = props;
  const id = useId();
  const field = useRef<HTMLTextAreaElement>(null);
  const [note, setNote] = useState('');
  const [error, setError] = useState<string | undefined>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /** Sends the confirmation; a refusal keeps the note. */
  async function confirm(): Promise<void> {
    const found = checkNote(note);
    setError(found);
    setProblem(undefined);
    if (found !== undefined) {
      field.current?.focus();
      return;
    }
    setSending(true);
    try {
      onDone(await confirmSumReview(mandate, note));
    } catch (failure: unknown) {
      setSending(false);
      if (failure instanceof SessionEndedError) {
        return;
      }
      const refused = refusedNote(failure);
      setError(refused);
      if (refused === undefined) {
        setProblem(sumReviewProblem(failure));
      } else {
        field.current?.focus();
      }
    }
  }

  return (
    <Modal title="Überprüft, keine Änderung">
      <p>
        Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
        <strong>{policyholderName(mandate.content.policyholder)}</strong>
      </p>
      <ul>
        <li>Die Versicherungssummen bleiben unverändert.</li>
        <li>
          Der Hinweis erscheint nach {yearsText(yearsAfterReview)} wieder, früher nur, wenn sich die
          Getreidepreise deutlich verändern.
        </li>
        <li>Der Vermerk steht danach im Änderungsprotokoll.</li>
      </ul>
      <label htmlFor={id}>Vermerk</label>
      <textarea
        ref={field}
        id={id}
        autoComplete="off"
        required
        rows={3}
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={error === undefined ? `${id}-hint` : `${id}-hint ${id}-error`}
        value={note}
        onChange={(event) => {
          setNote(event.target.value);
        }}
      />
      <p id={`${id}-hint`} className="hint">
        Zum Beispiel: Mit dem Mitglied besprochen. Bitte nur angeben, was für die Überprüfung nötig
        ist.
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error" role="alert">
          {error}
        </p>
      )}
      {problem !== undefined && <p role="alert">{problem}</p>}
      <div className="dialog-actions">
        <button type="button" disabled={sending} onClick={onCancel}>
          Abbrechen
        </button>
        <button type="button" className="primary" disabled={sending} onClick={() => void confirm()}>
          Überprüfung bestätigen
        </button>
      </div>
    </Modal>
  );
}
