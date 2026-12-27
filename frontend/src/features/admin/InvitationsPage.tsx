/**
 * Page `/verwaltung/einladungen`: invitation codes of the administrators (002 US1; FR-001 to
 * FR-007; contracts/ui.md: Verwaltung).
 *
 * A created code is shown exactly once and kept only in the state of this page; it is never
 * written to the browser storage, the URL or the history (FR-003). Creating a code needs a renewed
 * login (FR-001); revoking asks first. Without an organisation no code can be created (006 FR-004).
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useOrganisation } from '../../app/OrganisationContext';
import { useSession } from '../../app/SessionContext';
import { AdminPage } from './AdminPage';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import {
  createInvitation,
  listOpenInvitations,
  revokeInvitation,
  type CreatedInvitation,
  type InvitationSummary,
} from './adminApi';
import { adminProblemText, needsRenewal } from './problems';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Longest note (data-model.md: Validierungsregeln note). */
const MAX_NOTE = 60;

/**
 * The page of invitation codes.
 *
 * @returns the page
 */
export function InvitationsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [search] = useSearchParams();
  const firstSetup = search.get('ersteinrichtung') === '1';
  const noteId = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [open, setOpen] = useState<readonly InvitationSummary[] | undefined>(undefined);
  const [note, setNote] = useState('');
  const [created, setCreated] = useState<CreatedInvitation | undefined>(undefined);
  const [revoking, setRevoking] = useState<InvitationSummary | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const { organisation } = useOrganisation();
  const organisationMissing = organisation === null;

  useEffect(() => {
    let active = true;
    listOpenInvitations().then(
      (found) => {
        if (active) {
          setOpen(found);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(adminProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows the failure of a request and reloads the list.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setRenewal('none');
      void refresh();
    }
    setMessage(refused(adminProblemText(error)));
    setReloads((count) => count + 1);
  }

  /**
   * Creates a code with the entered note.
   *
   * @param event the submit event
   */
  async function create(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setMessage(undefined);
    try {
      setCreated(await createInvitation(note.trim()));
      setNote('');
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    }
  }

  /** Revokes the code the administrator confirmed. */
  async function revoke(): Promise<void> {
    const target = revoking;
    setRevoking(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      await revokeInvitation(target.id);
      setMessage(succeeded(`Der Code „${target.note}“ wurde widerrufen.`));
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    }
  }

  return (
    <AdminPage>
      <h1>Einladungscodes</h1>
      {firstSetup && (
        <p className="notice">
          Die Ersteinrichtung ist abgeschlossen; Sie sind Administrator. Bitte ernennen Sie bald
          einen zweiten Administrator unter „Konten und Rollen“, damit die Verwaltung nicht an einer
          Person hängt.
        </p>
      )}
      {organisationMissing && (
        <p className="notice">
          Zuerst die Organisation anlegen: Einladungscodes sind erst möglich, wenn Name, Kurzname
          und ein Kontakt für Fragen zum Zugang angegeben sind.{' '}
          <Link to="/verwaltung/organisation">Organisation anlegen</Link>
        </p>
      )}
      <ResultMessage result={message} />
      {created !== undefined && (
        <section aria-labelledby="created-title" className="created-code box">
          <h2 id="created-title">Neuer Code für „{created.note}“</h2>
          <p>
            <output className="code-display">{created.code}</output>{' '}
            <button
              type="button"
              onClick={() =>
                void navigator.clipboard.writeText(created.code).catch(() => undefined)
              }
            >
              Kopieren
            </button>
          </p>
          <p>
            Gültig bis {formatDateTime(created.expiresAt)}. Bitte persönlich oder telefonisch
            übergeben, nicht per E-Mail. Der Code wird nur jetzt angezeigt.
          </p>
          <button
            type="button"
            onClick={() => {
              setCreated(undefined);
            }}
          >
            Code übergeben, schließen
          </button>
        </section>
      )}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Erzeugen eines Codes bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      <form
        method="post"
        autoComplete="off"
        className="box"
        onSubmit={(event) => void create(event)}
      >
        <label htmlFor={noteId}>Vermerk zur vorgesehenen Person</label>
        <input
          id={noteId}
          name="note"
          autoComplete="off"
          required
          maxLength={MAX_NOTE}
          value={note}
          onChange={(event) => {
            setNote(event.target.value);
          }}
        />
        <button type="submit" className="primary" disabled={!renewed || organisationMissing}>
          Neuen Code erzeugen
        </button>
      </form>
      <h2>Offene Codes</h2>
      {open?.length === 0 && <p>Keine offenen Einladungscodes.</p>}
      {open?.length !== undefined && open.length > 0 && (
        <TableScroll label="Tabelle der offenen Codes">
          <table>
            <thead>
              <tr>
                <th scope="col">Vermerk</th>
                <th scope="col">Erzeugt</th>
                <th scope="col">Von</th>
                <th scope="col">Gültig bis</th>
                <th scope="col">
                  <span className="visually-hidden">Aktion</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {open.map((invitation) => (
                <tr key={invitation.id}>
                  <td>{invitation.note}</td>
                  <td>{formatDateTime(invitation.createdAt)}</td>
                  <td>{invitation.createdBy}</td>
                  <td>{formatDateTime(invitation.expiresAt)}</td>
                  <td>
                    <button
                      type="button"
                      onClick={() => {
                        setRevoking(invitation);
                      }}
                    >
                      Widerrufen
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
      {revoking !== undefined && (
        <ConfirmDialog
          title="Code widerrufen"
          subject={`Code für „${revoking.note}“, gültig bis ${formatDateTime(revoking.expiresAt)}`}
          consequences={['Der Code kann danach nicht mehr eingelöst werden.']}
          confirmLabel="Code widerrufen"
          reversible
          onConfirm={() => void revoke()}
          onCancel={() => {
            setRevoking(undefined);
          }}
        />
      )}
    </AdminPage>
  );
}
