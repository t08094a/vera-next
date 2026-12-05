/**
 * Page `/verwaltung/konten`: overview of the accounts with state and roles (002 US6; FR-023;
 * 003 US4, FR-004; contracts/ui.md: Verwaltung: Kontenübersicht).
 *
 * Changes need a renewed login and ask first. The own account is not changeable; an account
 * keeps at least one role. Roles of locked accounts and of accounts waiting for a reset stay
 * unchanged (003 FR-002). Lock, unlock and reset are offered only in the fitting state; they
 * follow with US1 to US3 and are shown disabled until then. The server checks the same.
 */
import { useEffect, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminNav } from './AdminNav';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { formatDateTime } from '../../shared/format/date';
import { changeRoles, listAccounts, type ManagedAccount } from './adminApi';
import { adminProblemText, needsRenewal } from './problems';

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

/** Labels of the roles, in display order. */
const ROLES: readonly (readonly [Role, string])[] = [
  ['TRUSTED_PERSON', 'Vertrauensperson'],
  ['ADMINISTRATOR', 'Administrator'],
];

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
  const [message, setMessage] = useState<string | undefined>(undefined);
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
          setMessage(adminProblemText(error));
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
      setMessage(`Die Rollen von ${target.username} wurden geändert.`);
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (needsRenewal(error)) {
        setRenewal('none');
        void refresh();
      }
      setMessage(adminProblemText(error));
    }
    setReloads((count) => count + 1);
  }

  return (
    <section>
      <AdminNav />
      <h1>Konten und Rollen</h1>
      {message !== undefined && <p role="status">{message}</p>}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Ändern von Rollen bitte erneut mit Passwort und Passkey anmelden."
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
        <table>
          <thead>
            <tr>
              <th scope="col">Benutzerkennung</th>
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
              const changeable = !own && rolesChangeable(account);
              const draft = drafts[account.id] ?? account.roles;
              const changed =
                draft.length !== account.roles.length ||
                draft.some((role) => !account.roles.includes(role));
              return (
                <tr key={account.id}>
                  <td>{account.username}</td>
                  <td>
                    {ROLES.map(([role, label]) => (
                      <label key={role}>
                        <input
                          type="checkbox"
                          checked={draft.includes(role)}
                          disabled={!changeable}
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
                      <span>eigenes Konto</span>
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
                          <button key={label} type="button" disabled>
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
          ]}
          confirmLabel="Rollen speichern"
          onConfirm={() => void save()}
          onCancel={() => {
            setConfirming(undefined);
          }}
        />
      )}
    </section>
  );
}
