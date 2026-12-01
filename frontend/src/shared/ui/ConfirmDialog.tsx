/**
 * Confirmation before an irreversible action: exclusion, deletion as erroneous entry and
 * objection (FR-072, contracts/ui.md: Formulare); in the administration revocation, approval,
 * rejection and changes of roles (002 contracts/ui.md: Verwaltung).
 *
 * "Abbrechen" has the focus and the Enter key always cancels, also when the confirm button has
 * the focus, so that a confirmation is never the default and needs a deliberate click (or the
 * space key on the explicitly labelled button).
 */
import { useEffect, useId, useRef, type KeyboardEvent } from 'react';

/** Properties of {@link ConfirmDialog}. */
export interface ConfirmDialogProps {
  /** Title naming the action, for example "Ausschluss wegen Nichtzahlung". */
  readonly title: string;
  /** Number of the affected mandate, if the action concerns a mandate. */
  readonly mandateNumber?: string;
  /** Policyholder of the affected mandate, if the action concerns a mandate. */
  readonly policyholder?: string;
  /** Description of another affected object, for example an account (002 contracts/ui.md). */
  readonly subject?: string;
  /** Consequences of the action, one sentence each. */
  readonly consequences: readonly string[];
  /** Label of the confirm button naming the action, for example "Endgültig ausschließen". */
  readonly confirmLabel: string;
  /** Called after the deliberate confirmation. */
  readonly onConfirm: () => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * Modal confirmation dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function ConfirmDialog(props: ConfirmDialogProps): React.JSX.Element {
  const {
    title,
    mandateNumber,
    policyholder,
    subject,
    consequences,
    confirmLabel,
    onConfirm,
    onCancel,
  } = props;
  const titleId = useId();
  const cancelButton = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    cancelButton.current?.focus();
  }, []);

  /**
   * Cancels on Enter and Escape, wherever the focus is inside the dialog.
   *
   * @param event the key event
   */
  function handleKey(event: KeyboardEvent<HTMLDivElement>): void {
    if (event.key === 'Enter' || event.key === 'Escape') {
      event.preventDefault();
      event.stopPropagation();
      onCancel();
    }
  }

  return (
    <div className="dialog-backdrop">
      <div
        role="alertdialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="dialog"
        onKeyDown={handleKey}
      >
        <h2 id={titleId}>{title}</h2>
        {mandateNumber !== undefined && (
          <p>
            Mandat <strong>{mandateNumber}</strong>, Versicherungsnehmer{' '}
            <strong>{policyholder}</strong>
          </p>
        )}
        {subject !== undefined && <p>{subject}</p>}
        <ul>
          {consequences.map((consequence) => (
            <li key={consequence}>{consequence}</li>
          ))}
        </ul>
        <div className="dialog-actions">
          <button ref={cancelButton} type="button" onClick={onCancel}>
            Abbrechen
          </button>
          <button type="button" className="danger" onClick={onConfirm}>
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
