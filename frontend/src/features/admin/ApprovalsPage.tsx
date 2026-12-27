/**
 * Page `/verwaltung/freigaben`: decision about pending accounts (002 US3; FR-015 to FR-017;
 * contracts/ui.md: Verwaltung).
 *
 * Approving creates access and needs a renewed login; rejecting does not. Both ask first and name
 * the user name, so the administrator can compare it with the person (plan T-A2).
 */
import { useEffect, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminPage } from './AdminPage';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import {
  approveAccount,
  listPendingAccounts,
  rejectAccount,
  type PendingAccount,
} from './adminApi';
import { adminProblemText, needsRenewal } from './problems';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';

/** A decision waiting for confirmation. */
interface Decision {
  readonly account: PendingAccount;
  readonly approve: boolean;
}

/**
 * The page of pending accounts.
 *
 * @returns the page
 */
export function ApprovalsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [pending, setPending] = useState<readonly PendingAccount[] | undefined>(undefined);
  const [decision, setDecision] = useState<Decision | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    listPendingAccounts().then(
      (found) => {
        if (active) {
          setPending(found);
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

  /** Carries out the confirmed decision. */
  async function decide(): Promise<void> {
    const target = decision;
    setDecision(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      if (target.approve) {
        await approveAccount(target.account.id);
        setMessage(succeeded(`Das Konto ${target.account.username} ist freigeschaltet.`));
      } else {
        await rejectAccount(target.account.id);
        setMessage(succeeded(`Das Konto ${target.account.username} wurde abgelehnt.`));
      }
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (needsRenewal(error)) {
        setRenewal('none');
        void refresh();
      }
      setMessage(refused(adminProblemText(error)));
    }
    setReloads((count) => count + 1);
  }

  return (
    <AdminPage>
      <h1>Freigaben</h1>
      <ResultMessage result={message} />
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Freischalten eines Kontos bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {pending?.length === 0 && <p>Keine Konten warten auf Freigabe.</p>}
      {pending !== undefined && pending.length > 0 && (
        <TableScroll label="Tabelle der Freigaben">
          <table>
            <thead>
              <tr>
                <th scope="col">Benutzerkennung</th>
                <th scope="col">Angelegt</th>
                <th scope="col">Entscheidung bis</th>
                <th scope="col">Vermerk des Codes</th>
                <th scope="col">
                  <span className="visually-hidden">Aktionen</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {pending.map((account) => (
                <tr key={account.id}>
                  <td>{account.username}</td>
                  <td>{formatDateTime(account.registeredAt)}</td>
                  <td>{formatDateTime(account.decisionDeadline)}</td>
                  <td>{account.invitationNote ?? ''}</td>
                  <td>
                    <button
                      type="button"
                      disabled={!renewed}
                      onClick={() => {
                        setDecision({ account, approve: true });
                      }}
                    >
                      Freischalten
                    </button>{' '}
                    <button
                      type="button"
                      onClick={() => {
                        setDecision({ account, approve: false });
                      }}
                    >
                      Ablehnen
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
      {decision !== undefined && (
        <ConfirmDialog
          title={decision.approve ? 'Konto freischalten' : 'Konto ablehnen'}
          subject={`Benutzerkennung ${decision.account.username}${
            decision.account.invitationNote ? `, Vermerk „${decision.account.invitationNote}“` : ''
          }`}
          consequences={
            decision.approve
              ? [
                  'Bitte vorher die Benutzerkennung bei der Person erfragen und vergleichen.',
                  'Das Konto kann danach seine eigenen Mandate bearbeiten.',
                ]
              : [
                  'Die Ablehnung ist endgültig; die Person kann sich nicht mehr anmelden.',
                  'Für einen neuen Versuch braucht sie einen neuen Code.',
                ]
          }
          confirmLabel={decision.approve ? 'Konto freischalten' : 'Konto ablehnen'}
          reversible={decision.approve}
          onConfirm={() => void decide()}
          onCancel={() => {
            setDecision(undefined);
          }}
        />
      )}
    </AdminPage>
  );
}
