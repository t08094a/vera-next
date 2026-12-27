/**
 * Page `/entwuerfe`: the own drafts with form, mandate, subject, time and state; continue or delete
 * each (025 FR-006, FR-007, contracts/ui.md „Seite Meine Entwürfe“).
 */
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import {
  deleteDraft,
  draftPath,
  isContinuable,
  listDrafts,
  type DraftForm,
  type DraftState,
  type DraftSummary,
} from './draftsApi';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Name of a form in the list, for a new and an existing object. */
const FORM_LABELS: Readonly<Record<DraftForm, readonly [string, string]>> = {
  MANDATE_CREATE: ['Neues Mandat', 'Neues Mandat'],
  MANDATE_EDIT: ['Mandat bearbeiten', 'Mandat bearbeiten'],
  BUILDING: ['Neues Gebäude', 'Gebäude bearbeiten'],
  POSITION: ['Neue Position', 'Position bearbeiten'],
  POSITION_GROUP: ['Neue Gruppe', 'Gruppe bearbeiten'],
};

/** Text of a state (FR-007). */
const STATE_LABELS: Readonly<Record<DraftState, string>> = {
  OPEN: 'offen',
  SAVED: 'gespeichert',
  MANDATE_ARCHIVED: 'Mandat archiviert – nur löschen',
  OBJECT_DELETED: 'Objekt gelöscht – nur löschen',
};

/**
 * Name of the form of a draft.
 *
 * @param draft the draft
 * @returns the text
 */
export function formLabel(draft: DraftSummary): string {
  const [created, edited] = FORM_LABELS[draft.form];
  return draft.objectId === null || draft.objectId === undefined ? created : edited;
}

/**
 * The mandate of a draft: number and name, or the name entered for a new mandate.
 *
 * @param draft the draft
 * @returns the text
 */
function mandateText(draft: DraftSummary): string {
  if (draft.mandateNumber === null || draft.mandateNumber === undefined) {
    return draft.policyholder ?? 'Neues Mandat';
  }
  return `${String(draft.mandateNumber)} ${draft.policyholder ?? ''}`.trim();
}

/**
 * The time of the last save, with the days without change of a never saved new mandate.
 *
 * @param draft the draft
 * @returns the text
 */
function savedText(draft: DraftSummary): string {
  const days = draft.unchangedDays;
  const when = formatDateTime(draft.savedAt);
  if (days === null || days === undefined || days < 1) {
    return when;
  }
  return `${when} (seit ${String(days)} ${days === 1 ? 'Tag' : 'Tagen'} nicht geändert)`;
}

/**
 * The drafts page.
 *
 * @returns the page
 */
export function DraftsPage(): React.JSX.Element {
  const navigate = useNavigate();
  const [drafts, setDrafts] = useState<readonly DraftSummary[] | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [removing, setRemoving] = useState<DraftSummary | undefined>(undefined);
  const [message, setMessage] = useState<
    { readonly text: string; readonly done: boolean } | undefined
  >(undefined);

  useEffect(() => {
    let active = true;
    listDrafts().then(
      (loaded) => {
        if (active) {
          setDrafts(loaded);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setFailure('Die Entwürfe konnten nicht geladen werden. Bitte später erneut versuchen.');
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Deletes the draft after the confirmation.
   *
   * @param draft the draft
   */
  async function remove(draft: DraftSummary): Promise<void> {
    setRemoving(undefined);
    try {
      await deleteDraft(draft.id);
      setDrafts((current) => current?.filter((d) => d.id !== draft.id));
      setMessage({ text: 'Der Entwurf wurde gelöscht.', done: true });
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        setMessage({
          text: 'Der Entwurf konnte nicht gelöscht werden. Bitte erneut versuchen.',
          done: false,
        });
      }
    }
  }

  return (
    <section>
      <h1>Meine Entwürfe</h1>
      <p>
        Entwürfe sind Eingaben in Mandatsformularen, die noch nicht gespeichert sind. VERA löscht
        sie nicht von selbst; Sie entscheiden, ob Sie fortsetzen oder löschen.
      </p>
      {message !== undefined && (
        <p role="status" className={message.done ? 'success' : 'field-error'}>
          {message.text}
        </p>
      )}
      {failure !== undefined && <p role="alert">{failure}</p>}
      {drafts === undefined && failure === undefined && (
        <p aria-busy="true">Entwürfe werden geladen …</p>
      )}
      {drafts?.length === 0 && <p>Sie haben keine Entwürfe.</p>}
      {drafts !== undefined && drafts.length > 0 && (
        <TableScroll label="Tabelle der Entwürfe">
          <table>
            <thead>
              <tr>
                <th scope="col">Formular</th>
                <th scope="col">Mandat</th>
                <th scope="col">Gegenstand</th>
                <th scope="col">Gesichert</th>
                <th scope="col">Zustand</th>
                <th scope="col">Aktionen</th>
              </tr>
            </thead>
            <tbody>
              {drafts.map((draft) => (
                <tr key={draft.id}>
                  <td>{formLabel(draft)}</td>
                  <td>{mandateText(draft)}</td>
                  <td>{draft.subject ?? ''}</td>
                  <td>{savedText(draft)}</td>
                  <td>{STATE_LABELS[draft.state]}</td>
                  <td>
                    {isContinuable(draft.state) && (
                      <button
                        type="button"
                        onClick={() => {
                          void navigate(draftPath(draft));
                        }}
                      >
                        Fortsetzen
                      </button>
                    )}{' '}
                    <button
                      type="button"
                      onClick={() => {
                        setRemoving(draft);
                      }}
                    >
                      Löschen
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
      {removing !== undefined && (
        <ConfirmDialog
          title="Entwurf löschen"
          subject={`${formLabel(removing)} – ${mandateText(removing)}`}
          consequences={['Die nicht gespeicherten Eingaben gehen verloren.']}
          confirmLabel="Entwurf löschen"
          onConfirm={() => {
            void remove(removing);
          }}
          onCancel={() => {
            setRemoving(undefined);
          }}
        />
      )}
    </section>
  );
}
