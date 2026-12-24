/**
 * Question before the logout when drafts stay on the server or settings forms hold unsaved inputs
 * (025 FR-014, contracts/ui.md „Verlassen und Abmelden“). Without either the logout runs at once.
 */
import { useEffect, useId, useRef } from 'react';

/** Properties of {@link LogoutConfirmation}. */
export interface LogoutConfirmationProps {
  /** Number of drafts of the account. */
  readonly drafts: number;
  /** Whether a settings form holds unsaved inputs. */
  readonly unsaved: boolean;
  /** Whether the last inputs of the open mandate forms reached the server (code review 025). */
  readonly draftsSaved: boolean;
  /** Whether the number of drafts could not be read. */
  readonly countUnknown: boolean;
  /** Logs out. */
  readonly onLogout: () => void;
  /** Stays logged in. */
  readonly onCancel: () => void;
}

/**
 * The text about the drafts.
 *
 * @param drafts the number
 * @returns the sentence
 */
export function draftsText(drafts: number): string {
  return drafts === 1
    ? '1 Entwurf bleibt auf dem Server erhalten und ist nach der nächsten Anmeldung verfügbar.'
    : `${String(drafts)} Entwürfe bleiben auf dem Server erhalten und sind nach der nächsten Anmeldung verfügbar.`;
}

/**
 * The question; „Abbrechen“ has the focus.
 *
 * @param props the properties
 * @returns the dialog
 */
export function LogoutConfirmation(props: LogoutConfirmationProps): React.JSX.Element {
  const titleId = useId();
  const cancel = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    cancel.current?.focus();
  }, []);

  return (
    <div className="dialog-backdrop">
      <div role="alertdialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Abmelden?</h2>
        {!props.draftsSaved && (
          <p>
            Die letzten Eingaben in einem Mandatsformular konnten nicht als Entwurf gesichert werden
            und gehen beim Abmelden verloren.
          </p>
        )}
        {props.drafts > 0 && <p>{draftsText(props.drafts)}</p>}
        {props.countUnknown && <p>Ob Entwürfe vorliegen, konnte nicht geprüft werden.</p>}
        {props.unsaved && (
          <p>Ihre Änderungen in den Einstellungen sind nicht gespeichert und gehen verloren.</p>
        )}
        <div className="dialog-actions">
          <button type="button" onClick={props.onLogout}>
            Abmelden
          </button>{' '}
          <button ref={cancel} type="button" onClick={props.onCancel}>
            Abbrechen
          </button>
        </div>
      </div>
    </div>
  );
}
