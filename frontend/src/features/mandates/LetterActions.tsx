/**
 * One letter of a termination: preview, download, adding, replacing and removing (030 FR-010 to FR-015,
 * contracts/ui.md: Schreiben; 032 FR-002). An archived mandate accepts only a missing letter, which can be
 * removed for 24 hours (FR-014).
 */
import { useState } from 'react';
import { formatDate } from '../../shared/format/date';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { saveFile } from '../../shared/ui/saveFile';
import { formatDeadline } from './DeletionDialog';
import { LetterField, useLetterChoice } from './LetterField';
import {
  downloadLetter,
  downloadProblemText,
  LETTER_NAMES,
  letterDetails,
  letterProblemText,
  removeLetter,
  storeLetter,
  type Letter,
  type LetterPlace,
} from './lettersApi';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';

/** Warning before a letter is added to an archived mandate (FR-014). */
const FINAL_LETTER =
  'Das Schreiben lässt sich danach nicht ersetzen und nur 24 Stunden lang entfernen.';

/** Properties of {@link LetterActions}. */
export interface LetterActionsProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** Where the letter belongs. */
  readonly place: LetterPlace;
  /** The stored letter, if any. */
  readonly letter: Letter | null | undefined;
  /** When it was received, as an ISO date, for the heading of the preview (032 FR-004). */
  readonly receivedOn: string | null | undefined;
  /**
   * Called with the mandate after a change.
   *
   * @param mandate the changed mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/**
 * The letter with its actions.
 *
 * @param props the properties
 * @returns the letter, or that none is stored
 */
export function LetterActions(props: LetterActionsProps): React.JSX.Element {
  const { mandate, place, letter, receivedOn, onChanged } = props;
  const preview = useDocumentPreview();
  const [dialog, setDialog] = useState<'store' | 'remove' | undefined>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const archived = mandate.status === 'ARCHIVED';
  const stored = letter !== null && letter !== undefined;
  const removableUntil = letter?.removableUntil ?? undefined;
  const name = LETTER_NAMES[place.kind];

  /**
   * Runs a request and shows why it failed.
   *
   * @param request the request
   * @param describe describes an error of this request
   */
  async function run(
    request: () => Promise<void>,
    describe: (error: unknown) => string,
  ): Promise<void> {
    setBusy(true);
    setProblem(undefined);
    try {
      await request();
    } catch (error: unknown) {
      setProblem(describe(error));
    } finally {
      setBusy(false);
    }
  }

  /**
   * Fetches the letter; every call stands in the log as a reading access (032 FR-025).
   *
   * @returns the letter with the name for saving
   */
  async function load(): Promise<PreviewFile> {
    const file = await downloadLetter(mandate, place);
    const fallback = `${name}-${String(mandate.mandateNumber)}`;
    return { blob: file.blob, fileName: file.fileName ?? fallback };
  }

  /** Shows the letter above the page; it comes from someone else (032 FR-021). */
  function view(): void {
    const received =
      receivedOn === null || receivedOn === undefined
        ? []
        : [`eingegangen am ${formatDate(receivedOn)}`];
    setProblem(undefined);
    preview.open({
      title: name,
      details: [`Mandat ${String(mandate.mandateNumber)}`, ...received],
      origin: 'FOREIGN',
      load,
      describeProblem: downloadProblemText,
    });
  }

  /** Downloads the letter without a preview. */
  async function download(): Promise<void> {
    const file = await load();
    saveFile(file.blob, file.fileName);
  }

  /** Removes the letter after the confirmation. */
  async function remove(): Promise<void> {
    setDialog(undefined);
    onChanged(await removeLetter(mandate, place));
  }

  return (
    <>
      {stored ? (
        <button
          type="button"
          className="link"
          disabled={busy}
          onClick={view}
        >{`${name} (${letterDetails(letter)})`}</button>
      ) : (
        'Schreiben nicht hinterlegt'
      )}
      <span className="actions print-hidden">
        {stored && (
          <button
            type="button"
            aria-label={`${name} herunterladen`}
            disabled={busy}
            onClick={() => void run(download, downloadProblemText)}
          >
            Herunterladen
          </button>
        )}
        {(stored ? !archived : mandate.lettersAddable) && (
          <button
            type="button"
            aria-label={`${name} ${stored ? 'ersetzen' : 'hinzufügen'}`}
            disabled={busy}
            onClick={() => {
              setDialog('store');
            }}
          >
            {stored ? 'Ersetzen' : 'Schreiben hinzufügen'}
          </button>
        )}
        {stored && (!archived || removableUntil !== undefined) && (
          <button
            type="button"
            aria-label={`${name} entfernen`}
            disabled={busy}
            onClick={() => {
              setDialog('remove');
            }}
          >
            Entfernen
          </button>
        )}
        {removableUntil !== undefined && (
          <span className="hint">möglich bis {formatDeadline(removableUntil)} Uhr</span>
        )}
      </span>
      {problem !== undefined && <span role="alert">{problem}</span>}
      {preview.dialog}
      {dialog === 'remove' && (
        <ConfirmDialog
          title={`${name} entfernen`}
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          consequences={['Die bisherige Datei wird gelöscht.']}
          confirmLabel="Schreiben entfernen"
          onConfirm={() => void run(remove, letterProblemText)}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog === 'store' && (
        <StoreDialog
          mandate={mandate}
          place={place}
          replaces={stored}
          onDone={(changed) => {
            setDialog(undefined);
            setProblem(undefined);
            onChanged(changed);
          }}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
    </>
  );
}

/** Properties of {@link StoreDialog}. */
interface StoreDialogProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** Where the letter belongs. */
  readonly place: LetterPlace;
  /** Whether a stored letter is replaced. */
  readonly replaces: boolean;
  /**
   * Called with the mandate after storing.
   *
   * @param mandate the changed mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * Asks for the file and names the consequences before it is stored.
 *
 * @param props the properties
 * @returns the dialog
 */
function StoreDialog(props: StoreDialogProps): React.JSX.Element {
  const { mandate, place, replaces, onDone, onCancel } = props;
  const letter = useLetterChoice();
  const [sending, setSending] = useState(false);
  const consequences = [
    ...(replaces ? ['Die bisherige Datei wird gelöscht.'] : []),
    ...(mandate.status === 'ARCHIVED' ? [FINAL_LETTER] : []),
  ];

  /** Stores the chosen file. */
  async function confirm(): Promise<void> {
    if (letter.content === undefined) {
      return;
    }
    setSending(true);
    try {
      onDone(await storeLetter(mandate, place, letter.content));
    } catch (error: unknown) {
      letter.refuse(letterProblemText(error));
      setSending(false);
    }
  }

  return (
    <ConfirmDialog
      title={`${LETTER_NAMES[place.kind]} ${replaces ? 'ersetzen' : 'hinzufügen'}`}
      mandateNumber={String(mandate.mandateNumber)}
      policyholder={policyholderName(mandate.content.policyholder)}
      consequences={consequences}
      confirmLabel="Schreiben speichern"
      reversible={!replaces}
      confirmDisabled={letter.content === undefined}
      sending={sending}
      onConfirm={() => void confirm()}
      onCancel={onCancel}
    >
      <LetterField kind={place.kind} voluntary={false} choice={letter} disabled={sending} />
    </ConfirmDialog>
  );
}
