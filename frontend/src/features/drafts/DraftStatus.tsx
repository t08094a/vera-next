/**
 * Status line of the draft of a mandate form (025 FR-002, contracts/ui.md).
 */
import type { DraftStatus as Status } from './useDraft';

/** Properties of {@link DraftStatus}. */
export interface DraftStatusProps {
  /** Status of the draft. */
  readonly status: Status;
  /** Whether looking for an existing draft failed; then nothing is saved (code review 025). */
  readonly loadFailed?: boolean;
  /** Looks again for an existing draft. */
  readonly onRetry?: () => void;
}

/**
 * Formats the time of a save in Berlin time.
 *
 * @param at the time
 * @returns hours and minutes, for example `14:05`
 */
function timeOf(at: Date): string {
  return new Intl.DateTimeFormat('de-DE', {
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'Europe/Berlin',
  }).format(at);
}

/**
 * The text of a status.
 *
 * @param status the status
 * @returns the text, empty without change
 */
export function draftStatusText(status: Status): string {
  switch (status.state) {
    case 'idle':
      return '';
    case 'pending':
    case 'saving':
      return 'Entwurf wird gesichert …';
    case 'saved':
      return status.savedAt === undefined ? '' : `Entwurf gesichert um ${timeOf(status.savedAt)}`;
    case 'failed':
      return 'Entwurf nicht gesichert. Neuer Versuch bei der nächsten Eingabe.';
    case 'limited':
      return 'Entwurf nicht gesichert: zu viele Sicherungen in kurzer Zeit.';
    case 'tooLarge':
      return 'Entwurf nicht gesichert: Bitte speichern oder alte Entwürfe löschen.';
  }
}

/** States in which the inputs are not saved; they look like a warning, not like a hint. */
const NOT_SAVED: readonly Status['state'][] = ['failed', 'limited', 'tooLarge'];

/**
 * Shows whether the inputs are saved as draft; screen readers hear changes politely (a live
 * region without the role status, so it does not compete with the status messages of the forms).
 *
 * @param props the properties
 * @returns the status line
 */
export function DraftStatus(props: DraftStatusProps): React.JSX.Element {
  if (props.loadFailed === true) {
    return (
      <p role="alert" className="draft-status">
        Ob es einen Entwurf gibt, konnte nicht geprüft werden. Eingaben werden erst als Entwurf
        gesichert, wenn die Prüfung geklappt hat.{' '}
        <button type="button" onClick={props.onRetry}>
          Erneut prüfen
        </button>
      </p>
    );
  }
  return (
    <p
      aria-live="polite"
      className={
        NOT_SAVED.includes(props.status.state) ? 'draft-status warning' : 'draft-status hint'
      }
    >
      {draftStatusText(props.status)}
    </p>
  );
}
