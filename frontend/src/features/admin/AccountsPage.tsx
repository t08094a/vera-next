/**
 * Page `/verwaltung/konten`: roles of approved accounts (002 US6; FR-023; contracts/ui.md:
 * Verwaltung).
 *
 * Changes need a renewed login and ask first. The own account is not changeable; an account
 * keeps at least one role. The server checks the same and keeps the last administrator.
 */
import { useEffect, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminNav } from './AdminNav';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, type RenewalProgress } from '../auth/Renewal';
import { changeRoles, listAccounts, type AccountRoles } from './adminApi';
import { adminProblemText, needsRenewal } from './problems';

/** A role of an account. */
type Role = AccountRoles['roles'][number];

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
  const [accounts, setAccounts] = useState<readonly AccountRoles[] | undefined>(undefined);
  const [drafts, setDrafts] = useState<Readonly<Record<string, readonly Role[]>>>({});
  const [confirming, setConfirming] = useState<AccountRoles | undefined>(undefined);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = state?.reauthenticatedUntil;
  const renewed = renewal === 'complete' || (until !== undefined && until !== null);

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
  function toggle(account: AccountRoles, role: Role): void {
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
        until={renewed ? (until ?? undefined) : undefined}
        purpose="Vor dem Ändern von Rollen bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {accounts?.length === 0 && <p>Keine freigeschalteten Konten.</p>}
      {accounts !== undefined && accounts.length > 0 && (
        <table>
          <thead>
            <tr>
              <th scope="col">Benutzerkennung</th>
              <th scope="col">Rollen</th>
              <th scope="col">
                <span className="visually-hidden">Aktion</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {accounts.map((account) => {
              const own = account.username === state?.username;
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
                          disabled={own}
                          onChange={() => {
                            toggle(account, role);
                          }}
                        />
                        {label}
                      </label>
                    ))}
                  </td>
                  <td>
                    {own ? (
                      <span>eigenes Konto</span>
                    ) : (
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
