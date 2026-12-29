/**
 * Confirmation in a window above the page (031 FR-011), before an irreversible action: exclusion,
 * deletion as erroneous entry and objection (FR-072, contracts/ui.md: Formulare); in the
 * administration revocation, approval, rejection and changes of roles (002 contracts/ui.md:
 * Verwaltung).
 *
 * "Abbrechen" has the focus and the Enter key always cancels, also when the confirm button has
 * the focus, so that a confirmation is never the default and needs a deliberate click (or the
 * space key on the explicitly labelled button).
 */
import { useRef, type KeyboardEvent, type ReactNode } from 'react';
import { Modal } from './Modal';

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
  /** Fields the confirmation needs, for example the choice of a file (030). */
  readonly children?: ReactNode;
  /** Whether something is still missing for the confirmation. */
  readonly confirmDisabled?: boolean;
  /**
   * Whether the confirmed action is being sent. Cancelling is then impossible, because it would only
   * hide what happens anyway.
   */
  readonly sending?: boolean;
  /** Label of the confirm button naming the action, for example "Endgültig ausschließen". */
  readonly confirmLabel: string;
  /**
   * Whether VERA can take the action back; without it the confirm button is marked as a final action
   * (031 FR-012).
   */
  readonly reversible?: boolean;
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
    children,
    confirmDisabled = false,
    sending = false,
    confirmLabel,
    reversible = false,
    onConfirm,
    onCancel,
  } = props;
  const cancelButton = useRef<HTMLButtonElement>(null);

  /**
   * Cancels on Enter and Escape, wherever the focus is inside the dialog; only in a field Enter
   * keeps its meaning, for example opening the choice of a file or a list. While sending nothing cancels.
   *
   * @param event the key event
   */
  function handleKey(event: KeyboardEvent<HTMLDivElement>): void {
    const inField =
      event.target instanceof HTMLInputElement || event.target instanceof HTMLSelectElement;
    if ((event.key === 'Enter' && !inField) || event.key === 'Escape') {
      event.preventDefault();
      event.stopPropagation();
      if (!sending) {
        onCancel();
      }
    }
  }

  return (
    <Modal role="alertdialog" title={title} initialFocus={cancelButton} onKeyDown={handleKey}>
      {mandateNumber !== undefined && (
        <p>
          Mandat <strong>{mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholder}</strong>
        </p>
      )}
      {subject !== undefined && <p>{subject}</p>}
      {consequences.length > 0 && (
        <ul>
          {consequences.map((consequence) => (
            <li key={consequence}>{consequence}</li>
          ))}
        </ul>
      )}
      {children}
      {sending && <p role="status">Wird gespeichert …</p>}
      <div className="dialog-actions">
        <button ref={cancelButton} type="button" disabled={sending} onClick={onCancel}>
          Abbrechen
        </button>
        <button
          type="button"
          className={reversible ? 'primary' : 'danger'}
          disabled={confirmDisabled || sending}
          onClick={onConfirm}
        >
          {confirmLabel}
        </button>
      </div>
    </Modal>
  );
}
