/**
 * Page `/verwaltung/aufbewahrung`: deletion holds, approval of retention runs and confirmation
 * after a restore (004 contracts/ui.md: Seite „Aufbewahrung“).
 *
 * The approval shows counts only, never mandate numbers (FR-005a). Approving deletes data for good
 * and needs a renewed login and a confirmation.
 */
import { useEffect, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminNav } from './AdminNav';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { adminProblemText, needsRenewal } from './problems';
import {
  approveRetentionRun,
  getRetentionOverview,
  type Approval,
  type RetentionOverview,
} from './retentionApi';

/** Messages of this page that replace the general ones. */
const PROBLEMS: Readonly<Record<string, string>> = {
  APPROVAL_NOT_PENDING:
    'Diese Freigabe ist nicht mehr offen, zum Beispiel weil ein neuer Löschlauf andere Zahlen ermittelt hat. Die Seite wurde neu geladen.',
};

/**
 * The page of the retention administration.
 *
 * @returns the page
 */
export function RetentionPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [overview, setOverview] = useState<RetentionOverview | undefined>(undefined);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [confirming, setConfirming] = useState<Approval | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getRetentionOverview().then(
      (found) => {
        if (active) {
          setOverview(found);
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

  /** Carries out the confirmed approval. */
  async function approve(): Promise<void> {
    const target = confirming;
    setConfirming(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      const approved = await approveRetentionRun(target.id);
      setMessage(
        `Freigegeben am ${formatDateTime(approved.approvedAt ?? new Date().toISOString())} von ${
          approved.approvedBy ?? ''
        }. Der nächste Löschlauf führt die Löschungen aus.`,
      );
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (needsRenewal(error)) {
        setRenewal('none');
        void refresh();
      }
      setMessage(adminProblemText(error, PROBLEMS));
    }
    setReloads((count) => count + 1);
  }

  const approval = overview?.approval;

  return (
    <section>
      <AdminNav />
      <h1>Aufbewahrung</h1>
      {message !== undefined && <p role="status">{message}</p>}
      {approval !== undefined && (
        <ApprovalSection
          approval={approval}
          renewed={renewed}
          onApprove={() => {
            setConfirming(approval);
          }}
        />
      )}
      {approval?.status === 'PENDING' && (
        <Renewal
          renewal={renewal}
          until={until}
          purpose="Vor der Freigabe einer Löschung bitte erneut mit Passwort und Passkey anmelden."
          onPassword={() => {
            setRenewal('password');
          }}
          onComplete={async () => {
            setRenewal('complete');
            await refresh();
          }}
        />
      )}
      <h2>Löschsperren</h2>
      {overview?.holds.length === 0 && <p>Es bestehen keine Löschsperren.</p>}
      {confirming !== undefined && (
        <ConfirmDialog
          title="Löschung freigeben"
          subject={`${String(confirming.counts.mandates)} Mandate`}
          consequences={[
            `${String(confirming.counts.mandates)} Mandate werden beim nächsten Löschlauf endgültig gelöscht. Freigeben?`,
            'Gelöschte Daten lassen sich nicht wiederherstellen.',
          ]}
          confirmLabel="Löschung freigeben"
          onConfirm={() => void approve()}
          onCancel={() => {
            setConfirming(undefined);
          }}
        />
      )}
    </section>
  );
}

/**
 * The section „Freigabe“ with counts only (004 contracts/ui.md).
 *
 * @param props the properties
 * @param props.approval the open or approved approval
 * @param props.renewed whether the renewed login is valid
 * @param props.onApprove called to ask for the confirmation
 * @returns the section
 */
function ApprovalSection({
  approval,
  renewed,
  onApprove,
}: {
  readonly approval: Approval;
  readonly renewed: boolean;
  readonly onApprove: () => void;
}): React.JSX.Element {
  const { counts } = approval;
  return (
    <section aria-labelledby="freigabe">
      <h2 id="freigabe">Freigabe</h2>
      <p>
        {approval.firstRun
          ? `Der erste Löschlauf hat ${String(counts.mandates)} fällige Mandate gefunden. Vor der ersten Löschung ist eine Freigabe nötig.`
          : `Für ${String(counts.mandates)} Mandate ist eine Löschung fällig. Weil es mehr als 100 sind, wartet VERA auf Ihre Freigabe.`}
      </p>
      <ul>
        <li>
          Kontaktdaten, Bemerkungen und weitere nicht pflichtige Angaben löschen: {counts.reduce}
        </li>
        {counts.restrict > 0 && (
          <li>Für Vertrauenspersonen ausblenden (Einschränkung): {counts.restrict}</li>
        )}
        <li>Mandate vollständig löschen: {counts.erase}</li>
        <li>Reste gelöschter Fehlanlagen und Widersprüche entfernen: {counts.eraseResidue}</li>
      </ul>
      <p>
        Gelöschte Daten lassen sich nicht wiederherstellen. Bestehen Hinderungsgründe (z. B.
        Außenprüfung), setzen Sie zuerst eine Löschsperre.
      </p>
      {approval.status === 'PENDING' ? (
        <button type="button" disabled={!renewed} onClick={onApprove}>
          Löschung freigeben
        </button>
      ) : (
        <p>
          Freigegeben am {formatDateTime(approval.approvedAt ?? approval.createdAt)} von{' '}
          {approval.approvedBy ?? ''}.
        </p>
      )}
    </section>
  );
}
