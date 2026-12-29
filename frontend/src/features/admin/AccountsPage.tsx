/**
 * Page `/verwaltung/konten`: overview of the accounts with state and roles (002 US6; FR-023;
 * 003 US4, FR-004; contracts/ui.md: Verwaltung: Kontenübersicht).
 *
 * Changes need a renewed login and ask first. The own account is not changeable; an account
 * keeps at least one role. Roles of locked accounts and of accounts waiting for a reset stay
 * unchanged (003 FR-002). Lock, unlock and reset are offered only in the fitting state; locking
 * asks for a reason and then for confirmation (003 US1). A reset asks first and then shows the
 * code exactly once, only in the state of this page, never in storage or the URL; a reset code can
 * be revoked (003 US2). Unlock follows with US3 and is shown disabled until then. The server
 * checks the same.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminPage } from './AdminPage';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { formatDateTime } from '../../shared/format/date';
import {
  changeRoles,
  createResetCode,
  listAccounts,
  lockAccount,
  revokeResetCode,
  unlockAccount,
  type ManagedAccount,
} from './adminApi';
import { adminProblemText, needsRenewal } from './problems';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';

/** A role of an account. */
type Role = ManagedAccount['roles'][number];

/**
 * Describes the state of an account (contracts/ui.md: Verwaltung: Kontenübersicht).
 *
 * @param account the account
 * @returns one line per aspect: lock and reset
 */
export function stateTexts(account: ManagedAccount): string[] {
  const texts: string[] = [];
  if (account.locked) {
    const lockedAt = account.lockedAt ?? undefined;
    const lockedBy = account.lockedBy ?? undefined;
    const since = lockedAt === undefined ? '' : ` seit ${formatDateTime(lockedAt)}`;
    const by = lockedBy === undefined ? '' : ` von ${lockedBy}`;
    texts.push(`gesperrt${since}${by}`);
  }
  if (account.status === 'RESET_PENDING') {
    const end = account.resetCodeExpiresAt ?? undefined;
    texts.push(
      end !== undefined && new Date(end).getTime() > Date.now()
        ? `Zurücksetzen ausstehend, Code gültig bis ${formatDateTime(end)}`
        : 'Zurücksetzen ausstehend, Code abgelaufen',
    );
  }
  return texts.length === 0 ? ['freigeschaltet'] : texts;
}

/**
 * Lists the actions on another account that its state allows, without the change of roles.
 *
 * @param account the account
 * @returns the labels, in display order
 */
export function stateActions(account: ManagedAccount): string[] {
  const reset = account.status === 'RESET_PENDING';
  return [
    account.locked ? 'Entsperren' : 'Sperren',
    reset ? 'Neuen Rücksetzcode erzeugen' : 'Zurücksetzen',
    ...(reset ? ['Rücksetzcode widerrufen'] : []),
  ];
}

/**
 * Tells whether the roles of an account can be changed: approved and not locked (003 FR-002).
 *
 * @param account the account
 * @returns true if changeable
 */
function rolesChangeable(account: ManagedAccount): boolean {
  return account.status === 'ACTIVE' && !account.locked;
}

/** Longest reason of a lock (003 data-model.md: Validierungsregeln, accounts.lock.note). */
const MAX_LOCK_NOTE = 200;

/** Messages of a failed lock that replace the general ones. */
const LOCK_PROBLEMS: Readonly<Record<string, string>> = {
  VALIDATION_FAILED:
    'Der Grund ist Pflicht und darf höchstens 200 Zeichen haben: Buchstaben, Ziffern, Leerzeichen und . , - / ( ).',
  USAGE_LIMIT_EXCEEDED: 'Heute wurden bereits 10 Konten gesperrt. Morgen ist es wieder möglich.',
  OWN_ACCOUNT: 'Das eigene Konto kann nicht gesperrt werden.',
};

/** Messages of a failed reset that replace the general ones. */
const RESET_PROBLEMS: Readonly<Record<string, string>> = {
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 10 Rücksetzcodes erzeugt. Morgen ist es wieder möglich.',
  OWN_ACCOUNT: 'Das eigene Konto kann hier nicht zurückgesetzt werden.',
};

/** A reset code shown once after its creation. */
interface ShownResetCode {
  /** User name of the account. */
  readonly username: string;
  /** The value of the code. */
  readonly code: string;
  /** End of its validity. */
  readonly expiresAt: string;
}

/** Labels of the roles, in display order. */
const ROLES: readonly (readonly [Role, string])[] = [
  ['TRUSTED_PERSON', 'Vertrauensperson'],
  ['ADMINISTRATOR', 'Administrator'],
  ['EXPORT', 'Export'],
  ['DIRECT_DEBIT', 'Lastschrift'],
  ['OFFICE_MANAGER', 'Geschäftsführer'],
  ['OFFICE_CLERK', 'Schreibkraft'],
];

/**
 * What an account can do with a role that reaches mandates of others, before it is granted.
 *
 * @param role the role
 * @param username the account
 * @returns the question, or undefined for a role that does not reach them
 */
function grantText(role: Role, username: string): string | undefined {
  switch (role) {
    case 'EXPORT':
      return `Mit der Rolle Export kann ${username} alle Mandatsdaten exportieren. Vergeben?`;
    case 'DIRECT_DEBIT':
      return `Mit der Rolle Lastschrift kann ${username} die SEPA-Lastschriftdatei für den Jahresbeitrag mit Namen, IBAN und Beträgen aller Mandate erzeugen. Vergeben?`;
    case 'OFFICE_MANAGER':
      return `Mit der Rolle Geschäftsführer sieht ${username} Meldungen und Versicherungsscheine aller Mandate, erledigt die Meldungen und stellt Rückfragen. Vergeben?`;
    case 'OFFICE_CLERK':
      return `Mit der Rolle Schreibkraft sieht ${username} Meldungen und Versicherungsscheine aller Mandate. Vergeben?`;
    default:
      return undefined;
  }
}

/**
 * What the newly chosen roles allow (005 FR-018, 009 FR-003, 046 FR-003).
 *
 * @param account the account with its roles until now
 * @param chosen the chosen roles
 * @returns one text per new role that reaches mandates of others
 */
function grantTexts(account: ManagedAccount, chosen: readonly Role[]): string[] {
  return chosen
    .filter((role) => !account.roles.includes(role))
    .flatMap((role) => grantText(role, account.username) ?? []);
}

/** Roles an administrator may add or remove at the own account (005 FR-018, 009 FR-003). */
const SELF_GRANTABLE: readonly Role[] = ['EXPORT', 'DIRECT_DEBIT'];

/** Hint at the own account. */
const OWN_HINT =
  'Eigene Rollen außer Export und Lastschrift kann nur ein anderer Administrator ändern.';

/** Messages of a failed change of roles that replace the general ones (005 FR-018). */
const ROLE_PROBLEMS: Readonly<Record<string, string>> = {
  OWN_ACCOUNT: OWN_HINT,
};

/**
 * Tells whether a role can be switched in a row: at the own account only „Export“ and „Lastschrift“
 * (005 FR-018, 009 FR-003).
 *
 * @param account the account
 * @param role the role
 * @param own whether it is the own account
 * @returns true if the checkbox is enabled
 */
function roleSwitchable(account: ManagedAccount, role: Role, own: boolean): boolean {
  return rolesChangeable(account) && (!own || SELF_GRANTABLE.includes(role));
}

/** Shown for a trusted person without stored name or phone (023 FR-005). */
const NOT_STORED = 'nicht gepflegt';

/**
 * Name or phone of a trusted person, read only (023 FR-005); empty for other roles.
 *
 * @param account the row
 * @param value the stored value, or `null`
 * @returns the text of the cell
 */
function contactText(account: ManagedAccount, value: string | null | undefined): string {
  if (!account.roles.includes('TRUSTED_PERSON')) {
    return '';
  }
  return value ?? NOT_STORED;
}

/**
 * The page of accounts and roles.
 *
 * @returns the page
 */
export function AccountsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [accounts, setAccounts] = useState<readonly ManagedAccount[] | undefined>(undefined);
  const [drafts, setDrafts] = useState<Readonly<Record<string, readonly Role[]>>>({});
  const [confirming, setConfirming] = useState<ManagedAccount | undefined>(undefined);
  const [locking, setLocking] = useState<ManagedAccount | undefined>(undefined);
  const [lockNote, setLockNote] = useState('');
  const [confirmingLock, setConfirmingLock] = useState(false);
  const [resetting, setResetting] = useState<ManagedAccount | undefined>(undefined);
  const [revoking, setRevoking] = useState<ManagedAccount | undefined>(undefined);
  const [unlocking, setUnlocking] = useState<ManagedAccount | undefined>(undefined);
  const [shownCode, setShownCode] = useState<ShownResetCode | undefined>(undefined);
  const lockNoteId = useId();
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    listAccounts().then(
      (found) => {
        if (active) {
          setAccounts(found);
          setDrafts(Object.fromEntries(found.map((account) => [account.id, account.roles])));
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
   * Switches a role in the draft of an account.
   *
   * @param account the account
   * @param role the role
   */
  function toggle(account: ManagedAccount, role: Role): void {
    const current = drafts[account.id] ?? account.roles;
    const next = current.includes(role)
      ? current.filter((existing) => existing !== role)
      : ROLES.map(([known]) => known).filter((known) => known === role || current.includes(known));
    setDrafts({ ...drafts, [account.id]: next });
  }

  /** Saves the confirmed roles. */
  async function save(): Promise<void> {
    const target = confirming;
    setConfirming(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      await changeRoles(target.id, [...(drafts[target.id] ?? target.roles)]);
      setMessage(succeeded(`Die Rollen von ${target.username} wurden geändert.`));
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (needsRenewal(error)) {
        setRenewal('none');
        void refresh();
      }
      setMessage(refused(adminProblemText(error, ROLE_PROBLEMS)));
    }
    setReloads((count) => count + 1);
  }

  /**
   * Opens the confirmation of a lock after the reason was entered.
   *
   * @param event the submit event
   */
  function askLock(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    if (lockNote.trim() !== '') {
      setConfirmingLock(true);
    }
  }

  /** Ends the lock dialog without change. */
  function cancelLock(): void {
    setConfirmingLock(false);
    setLocking(undefined);
    setLockNote('');
  }

  /** Locks the confirmed account. */
  async function lock(): Promise<void> {
    const target = locking;
    setConfirmingLock(false);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      await lockAccount(target.id, lockNote);
      setMessage(
        succeeded(`Das Konto ${target.username} wurde gesperrt. Seine Sitzungen sind beendet.`),
      );
      setLocking(undefined);
      setLockNote('');
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (needsRenewal(error)) {
        setRenewal('none');
        void refresh();
      }
      setMessage(refused(adminProblemText(error, LOCK_PROBLEMS)));
    }
    setReloads((count) => count + 1);
  }

  /**
   * Handles a failed change of an account.
   *
   * @param error the error
   * @param overrides messages of the action
   */
  function failed(error: unknown, overrides: Readonly<Record<string, string>>): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setRenewal('none');
      void refresh();
    }
    setMessage(refused(adminProblemText(error, overrides)));
  }

  /** Creates a reset code for the confirmed account and shows it once. */
  async function reset(): Promise<void> {
    const target = resetting;
    setResetting(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      const created = await createResetCode(target.id);
      setShownCode({
        username: target.username,
        code: created.code,
        expiresAt: created.expiresAt,
      });
      setMessage(
        succeeded(
          `Für das Konto ${target.username} wurde ein Rücksetzcode erzeugt. Seine Sitzungen sind beendet.`,
        ),
      );
    } catch (error: unknown) {
      failed(error, RESET_PROBLEMS);
    }
    setReloads((count) => count + 1);
  }

  /** Revokes the reset code of the confirmed account. */
  async function revoke(): Promise<void> {
    const target = revoking;
    setRevoking(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      await revokeResetCode(target.id);
      setMessage(
        succeeded(
          `Der Rücksetzcode von ${target.username} wurde widerrufen. Die bisherigen Faktoren gelten wieder.`,
        ),
      );
    } catch (error: unknown) {
      failed(error, {});
    }
    setReloads((count) => count + 1);
  }

  /** Ends the lock of the confirmed account. */
  async function unlock(): Promise<void> {
    const target = unlocking;
    setUnlocking(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      await unlockAccount(target.id);
      setMessage(succeeded(`Das Konto ${target.username} wurde entsperrt.`));
    } catch (error: unknown) {
      failed(error, {});
    }
    setReloads((count) => count + 1);
  }

  /**
   * Opens the dialog of an action of a row.
   *
   * @param label the label of the action
   * @param account the account
   */
  function act(label: string, account: ManagedAccount): void {
    setMessage(undefined);
    if (label === 'Sperren') {
      setLockNote('');
      setLocking(account);
    } else if (label === 'Entsperren') {
      setUnlocking(account);
    } else if (label === 'Rücksetzcode widerrufen') {
      setRevoking(account);
    } else {
      setResetting(account);
    }
  }

  return (
    <AdminPage>
      <h1>Konten und Rollen</h1>
      <ResultMessage result={message} />
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Ändern von Rollen, dem Sperren, dem Entsperren und dem Zurücksetzen bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {accounts?.length === 0 && <p>Keine Konten.</p>}
      {accounts !== undefined && accounts.length > 0 && (
        <TableScroll label="Tabelle der Konten">
          <table>
            <thead>
              <tr>
                <th scope="col">Benutzerkennung</th>
                <th scope="col">Name</th>
                <th scope="col">Telefon</th>
                <th scope="col">Rollen</th>
                <th scope="col">Zustand</th>
                <th scope="col">Vermerk</th>
                <th scope="col">
                  <span className="visually-hidden">Aktionen</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {accounts.map((account) => {
                const own = account.username === state?.username;
                const changeable = rolesChangeable(account);
                const draft = drafts[account.id] ?? account.roles;
                const changed =
                  draft.length !== account.roles.length ||
                  draft.some((role) => !account.roles.includes(role));
                return (
                  <tr key={account.id}>
                    <td>{account.username}</td>
                    <td>{contactText(account, account.contactName)}</td>
                    <td>{contactText(account, account.contactPhone)}</td>
                    <td>
                      {ROLES.map(([role, label]) => (
                        <label key={role}>
                          <input
                            type="checkbox"
                            checked={draft.includes(role)}
                            disabled={!roleSwitchable(account, role, own)}
                            onChange={() => {
                              toggle(account, role);
                            }}
                          />
                          {label}
                        </label>
                      ))}
                    </td>
                    <td>
                      {stateTexts(account).map((text) => (
                        <div key={text}>{text}</div>
                      ))}
                    </td>
                    <td>{account.locked ? account.lockNote : null}</td>
                    <td>
                      {own ? (
                        <>
                          <span>eigenes Konto</span> <span className="hint">{OWN_HINT}</span>{' '}
                          {changeable && (
                            <button
                              type="button"
                              disabled={!renewed || !changed || draft.length === 0}
                              onClick={() => {
                                setConfirming(account);
                              }}
                            >
                              Rollen ändern
                            </button>
                          )}
                        </>
                      ) : (
                        <>
                          {changeable && (
                            <button
                              type="button"
                              disabled={!renewed || !changed || draft.length === 0}
                              onClick={() => {
                                setConfirming(account);
                              }}
                            >
                              Rollen ändern
                            </button>
                          )}
                          {stateActions(account).map((label) => (
                            <button
                              key={label}
                              type="button"
                              disabled={!renewed}
                              onClick={() => {
                                act(label, account);
                              }}
                            >
                              {label}
                            </button>
                          ))}
                        </>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </TableScroll>
      )}
      {shownCode !== undefined && (
        <section aria-labelledby="reset-code-title" className="created-code box">
          <h2 id="reset-code-title">Rücksetzcode für {shownCode.username}</h2>
          <p>
            <output className="code-display">{shownCode.code}</output>{' '}
            <button
              type="button"
              onClick={() =>
                void navigator.clipboard.writeText(shownCode.code).catch(() => undefined)
              }
            >
              Kopieren
            </button>
          </p>
          <p>
            Gültig bis {formatDateTime(shownCode.expiresAt)}. Bitte zusammen mit der Benutzerkennung{' '}
            {shownCode.username} persönlich oder telefonisch übergeben, nicht per E-Mail. Der Code
            wird nur jetzt angezeigt.
          </p>
          <button
            type="button"
            onClick={() => {
              setShownCode(undefined);
            }}
          >
            Code übergeben, schließen
          </button>
        </section>
      )}
      {resetting !== undefined && (
        <ConfirmDialog
          title={
            resetting.status === 'RESET_PENDING' ? 'Neuen Rücksetzcode erzeugen' : 'Zurücksetzen'
          }
          subject={`Benutzerkennung ${resetting.username}`}
          consequences={[
            'Eine Anmeldung mit den bisherigen Faktoren ist sofort nicht mehr möglich; alle Sitzungen des Kontos enden.',
            'Der Code gilt 24 Stunden. Mit ihm richtet die Person Passwort, Passkey und Ersatzcodes neu ein; Mandate und Rollen bleiben.',
            ...(resetting.status === 'RESET_PENDING'
              ? ['Der bisherige Rücksetzcode wird ersetzt und gilt nicht mehr.']
              : []),
          ]}
          confirmLabel="Rücksetzcode erzeugen"
          reversible
          onConfirm={() => void reset()}
          onCancel={() => {
            setResetting(undefined);
          }}
        />
      )}
      {unlocking !== undefined && (
        <ConfirmDialog
          title="Konto entsperren"
          subject={`Benutzerkennung ${unlocking.username}`}
          consequences={[
            unlocking.status === 'RESET_PENDING'
              ? 'Das Konto kehrt in den Zustand vor der Sperre zurück: Zurücksetzen ausstehend; ein gültiger Rücksetzcode bleibt verwendbar.'
              : 'Das Konto kehrt in den Zustand vor der Sperre zurück: Anmeldung mit den bisherigen Faktoren.',
            'Der Grund der Sperre wird gelöscht. Die Person sieht bei der nächsten Anmeldung einmal den Sperrzeitraum.',
          ]}
          confirmLabel="Konto entsperren"
          reversible
          onConfirm={() => void unlock()}
          onCancel={() => {
            setUnlocking(undefined);
          }}
        />
      )}
      {revoking !== undefined && (
        <ConfirmDialog
          title="Rücksetzcode widerrufen"
          subject={`Benutzerkennung ${revoking.username}`}
          consequences={[
            'Der Rücksetzcode gilt nicht mehr; eine laufende Neueinrichtung endet.',
            'Danach gelten die bisherigen Faktoren des Kontos wieder.',
          ]}
          confirmLabel="Rücksetzcode widerrufen"
          reversible
          onConfirm={() => void revoke()}
          onCancel={() => {
            setRevoking(undefined);
          }}
        />
      )}
      {locking !== undefined && (
        <form method="post" autoComplete="off" className="box" onSubmit={askLock}>
          <h2>Konto {locking.username} sperren</h2>
          <label htmlFor={lockNoteId}>Grund</label>
          <input
            id={lockNoteId}
            name="note"
            autoComplete="off"
            required
            maxLength={MAX_LOCK_NOTE}
            aria-describedby={`${lockNoteId}-hint`}
            value={lockNote}
            onChange={(event) => {
              setLockNote(event.target.value);
            }}
          />
          <p id={`${lockNoteId}-hint`} className="hint">
            Keine Angaben aus Mandaten, keine Gesundheits- oder vergleichbar sensiblen Angaben.
          </p>
          <button type="submit" className="primary" disabled={!renewed}>
            Weiter
          </button>
          <button type="button" onClick={cancelLock}>
            Abbrechen
          </button>
        </form>
      )}
      {locking !== undefined && confirmingLock && (
        <ConfirmDialog
          title="Konto sperren"
          subject={`Benutzerkennung ${locking.username}, Grund: ${lockNote}`}
          consequences={[
            'Alle Sitzungen des Kontos enden sofort; eine Anmeldung ist bis zum Entsperren nicht möglich.',
            'Mandate, Passwort, Passkeys und Ersatzcodes des Kontos bleiben erhalten.',
          ]}
          confirmLabel="Konto sperren"
          reversible
          onConfirm={() => void lock()}
          onCancel={() => {
            setConfirmingLock(false);
          }}
        />
      )}
      {confirming !== undefined && (
        <ConfirmDialog
          title="Rollen ändern"
          subject={`Benutzerkennung ${confirming.username}: ${(drafts[confirming.id] ?? [])
            .map((role) => ROLES.find(([known]) => known === role)?.[1] ?? role)
            .join(', ')}`}
          consequences={[
            'Die Änderung wirkt mit der nächsten Anfrage des Kontos.',
            'Die Rolle Administrator erlaubt Codes, Freigaben und Rollen, aber keinen Zugriff auf fremde Mandate.',
            ...grantTexts(confirming, drafts[confirming.id] ?? []),
          ]}
          confirmLabel="Rollen speichern"
          reversible
          onConfirm={() => void save()}
          onCancel={() => {
            setConfirming(undefined);
          }}
        />
      )}
    </AdminPage>
  );
}
