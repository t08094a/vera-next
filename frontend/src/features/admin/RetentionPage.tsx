/**
 * Page `/verwaltung/aufbewahrung`: deletion holds, approval of retention runs and confirmation
 * after a restore (004 contracts/ui.md: Seite „Aufbewahrung“).
 *
 * The approval shows counts only, never mandate numbers (FR-005a). Approving deletes data for good
 * and needs a renewed login and a confirmation. A hold is accepted for every valid number with the
 * same answer, whether or not the mandate exists (FR-011a).
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { AdminPage } from './AdminPage';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { adminProblemText, needsRenewal } from './problems';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import {
  approveRetentionRun,
  confirmRestoreHolds,
  getRetentionOverview,
  needsAttention,
  requestHoldLift,
  revokeHoldLift,
  setDeletionHold,
  type Approval,
  type Hold,
  type HoldInput,
  type RestoreState,
  type RetentionOverview,
} from './retentionApi';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Messages of this page that replace the general ones. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ALREADY_CONFIRMED: 'Die Löschsperren wurden bereits bestätigt. Die Seite wurde neu geladen.',
  NO_RESTORE_IN_PROGRESS:
    'Es läuft keine Wiederherstellung mehr; die fälligen Löschungen sind ausgeführt. Die Seite wurde neu geladen.',
  APPROVAL_NOT_PENDING:
    'Diese Freigabe ist nicht mehr offen, zum Beispiel weil ein neuer Löschlauf andere Zahlen ermittelt hat. Die Seite wurde neu geladen.',
  HOLD_EXISTS: 'Für diesen Umfang besteht bereits eine Löschsperre.',
  LIFT_ALREADY_REQUESTED:
    'Für diese Löschsperre ist bereits eine Aufhebung angesetzt. Die Seite wurde neu geladen.',
  NO_LIFT_REQUESTED:
    'Für diese Löschsperre ist keine Aufhebung mehr angesetzt. Die Seite wurde neu geladen.',
  VALIDATION_FAILED:
    'Bitte die Eingaben prüfen: Mandatsnummer mit 5 Ziffern (10000 bis 99999), ein Grund und ein Vermerk mit höchstens 200 Zeichen aus Buchstaben, Ziffern, Leerzeichen und . , - / ( ).',
  NOT_FOUND: 'Diese Löschsperre besteht nicht mehr. Die Seite wurde neu geladen.',
};

/** Longest note of a hold (004 data-model.md: deletion_holds.note). */
const MAX_NOTE = 200;

/** Kinds of reason with their labels (contracts/ui.md: Löschsperre setzen). */
const REASONS: readonly (readonly [Hold['reasonKind'], string])[] = [
  ['TAX_AUDIT', 'Außenprüfung'],
  ['CLAIM', 'Anspruch'],
  ['OTHER_LEGAL', 'sonstiger gesetzlicher Grund'],
];

/**
 * The scope of a hold as shown in the list.
 *
 * @param hold the hold
 * @returns „Ganze Instanz“ or „Mandat 12345“
 */
function scopeLabel(hold: Hold): string {
  return hold.scope === 'INSTANCE' ? 'Ganze Instanz' : `Mandat ${String(hold.mandateNumber)}`;
}

/**
 * The label of a kind of reason.
 *
 * @param kind the kind
 * @returns the label
 */
function reasonLabel(kind: Hold['reasonKind']): string {
  return REASONS.find(([known]) => known === kind)?.[1] ?? kind;
}

/** An action on a hold that waits for its confirmation. */
interface PendingHoldAction {
  readonly kind: 'lift' | 'revoke';
  readonly hold: Hold;
}

/**
 * The page of the retention administration.
 *
 * @returns the page
 */
export function RetentionPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [overview, setOverview] = useState<RetentionOverview | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [confirming, setConfirming] = useState<Approval | undefined>(undefined);
  const [holdAction, setHoldAction] = useState<PendingHoldAction | undefined>(undefined);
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
          setMessage(refused(adminProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows a failed action; an expired renewed login shows the form again.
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
    setMessage(refused(adminProblemText(error, PROBLEMS)));
  }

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
        succeeded(
          `Freigegeben am ${formatDateTime(approved.approvedAt ?? new Date().toISOString())} von ${
            approved.approvedBy ?? ''
          }. Der nächste Löschlauf führt die Löschungen aus.`,
        ),
      );
    } catch (error: unknown) {
      failed(error);
    }
    setReloads((count) => count + 1);
  }

  /** Confirms after a restore that the holds are current. */
  async function confirmHolds(): Promise<void> {
    setMessage(undefined);
    try {
      const confirmed = await confirmRestoreHolds();
      setMessage(
        succeeded(
          `${confirmedText(confirmed)} Der nächste Löschlauf führt die fälligen Löschungen aus.`,
        ),
      );
    } catch (error: unknown) {
      failed(error);
    }
    setReloads((count) => count + 1);
  }

  /** Carries out the confirmed lifting or revocation. */
  async function changeHold(): Promise<void> {
    const target = holdAction;
    setHoldAction(undefined);
    if (target === undefined) {
      return;
    }
    setMessage(undefined);
    try {
      if (target.kind === 'lift') {
        const lifted = await requestHoldLift(target.hold.id);
        setMessage(
          succeeded(
            `Aufhebung der Löschsperre (${scopeLabel(lifted)}) angesetzt, frühestens wirksam am ${formatDateTime(
              lifted.liftEffectiveAt ?? new Date().toISOString(),
            )}.`,
          ),
        );
      } else {
        const kept = await revokeHoldLift(target.hold.id);
        setMessage(
          succeeded(
            `Aufhebung zurückgenommen. Die Löschsperre (${scopeLabel(kept)}) wirkt weiter.`,
          ),
        );
      }
    } catch (error: unknown) {
      failed(error);
    }
    setReloads((count) => count + 1);
  }

  /**
   * Sets a hold.
   *
   * @param input the checked input
   * @returns whether it was set
   */
  async function setHold(input: HoldInput): Promise<boolean> {
    setMessage(undefined);
    try {
      const hold = await setDeletionHold(input);
      setMessage(
        succeeded(
          hold.scope === 'INSTANCE'
            ? 'Löschsperre für die ganze Instanz gesetzt.'
            : `Löschsperre für Mandat ${String(input.mandateNumber)} gesetzt.`,
        ),
      );
      setReloads((count) => count + 1);
      return true;
    } catch (error: unknown) {
      failed(error);
      return false;
    }
  }

  const approval = overview?.approval;
  const restore = overview?.restore;

  return (
    <AdminPage attention={overview === undefined ? undefined : needsAttention(overview)}>
      <h1>Aufbewahrung</h1>
      <ResultMessage result={message} />
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor der Freigabe einer Löschung, vor dem Setzen oder Aufheben einer Löschsperre und vor der Bestätigung nach einer Wiederherstellung bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {restore !== undefined && (
        <RestoreSection restore={restore} renewed={renewed} onConfirm={() => void confirmHolds()} />
      )}
      {approval !== undefined && (
        <ApprovalSection
          approval={approval}
          renewed={renewed}
          onApprove={() => {
            setConfirming(approval);
          }}
        />
      )}
      <HoldsSection
        holds={overview?.holds}
        renewed={renewed}
        onAction={(action) => {
          setHoldAction(action);
        }}
      />
      <HoldForm renewed={renewed} onSet={setHold} />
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
      {holdAction?.kind === 'lift' && (
        <ConfirmDialog
          title="Löschsperre aufheben"
          subject={scopeLabel(holdAction.hold)}
          consequences={[
            'Die Sperre wirkt noch 7 Tage weiter. Danach werden fällige Löschungen ausgeführt. Aufheben?',
          ]}
          confirmLabel="Aufheben"
          reversible
          onConfirm={() => void changeHold()}
          onCancel={() => {
            setHoldAction(undefined);
          }}
        />
      )}
      {holdAction?.kind === 'revoke' && (
        <ConfirmDialog
          title="Aufhebung zurücknehmen"
          subject={scopeLabel(holdAction.hold)}
          consequences={['Die Löschsperre wirkt ohne angesetzte Aufhebung weiter.']}
          confirmLabel="Aufhebung zurücknehmen"
          reversible
          onConfirm={() => void changeHold()}
          onCancel={() => {
            setHoldAction(undefined);
          }}
        />
      )}
    </AdminPage>
  );
}

/**
 * The text of a given confirmation.
 *
 * @param restore the state with the confirmation
 * @returns „Bestätigt am … von ….“
 */
function confirmedText(restore: RestoreState): string {
  return `Bestätigt am ${formatDateTime(restore.holdsConfirmedAt ?? new Date().toISOString())} von ${
    restore.holdsConfirmedBy ?? ''
  }.`;
}

/**
 * The section „Wiederherstellung“ (004 contracts/ui.md; FR-016): until the holds are confirmed
 * and the due deletions are done, trusted persons cannot open mandates.
 *
 * @param props the properties
 * @param props.restore the state after the restore
 * @param props.renewed whether the renewed login is valid
 * @param props.onConfirm called to confirm the holds
 * @returns the section
 */
function RestoreSection({
  restore,
  renewed,
  onConfirm,
}: {
  readonly restore: RestoreState;
  readonly renewed: boolean;
  readonly onConfirm: () => void;
}): React.JSX.Element {
  return (
    <section aria-labelledby="wiederherstellung" className="box">
      <h2 id="wiederherstellung">Wiederherstellung</h2>
      <p>
        Die Datenbank wurde aus einer Sicherung wiederhergestellt. Bis die fälligen Löschungen
        ausgeführt sind, können Vertrauenspersonen keine Mandate öffnen. Prüfen Sie die Löschsperren
        unten und setzen Sie fehlende neu, die nach dem Sicherungszeitpunkt gesetzt worden waren.
      </p>
      {restore.holdsConfirmedAt === undefined ? (
        <button type="button" className="primary" disabled={!renewed} onClick={onConfirm}>
          Löschsperren sind aktuell
        </button>
      ) : (
        <p>{confirmedText(restore)} Der nächste Löschlauf führt die fälligen Löschungen aus.</p>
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
    <section aria-labelledby="freigabe" className="box">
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
      <p className="warning">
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

/**
 * The list of the deletion holds with their state and actions (contracts/ui.md: Löschsperren).
 *
 * @param props the properties
 * @param props.holds the holds, undefined while loading
 * @param props.renewed whether the renewed login is valid
 * @param props.onAction called to ask for the confirmation of an action
 * @returns the section
 */
function HoldsSection({
  holds,
  renewed,
  onAction,
}: {
  readonly holds: readonly Hold[] | undefined;
  readonly renewed: boolean;
  readonly onAction: (action: PendingHoldAction) => void;
}): React.JSX.Element {
  const lifting = holds?.filter((hold) => hold.liftEffectiveAt !== undefined).length ?? 0;
  return (
    <section aria-labelledby="loeschsperren" className="box">
      <h2 id="loeschsperren">Löschsperren</h2>
      {lifting > 0 && (
        <p className="warning">
          Für {lifting} Löschsperren ist eine Aufhebung angesetzt. Prüfen Sie, ob sie mit dem
          Verantwortlichen abgestimmt ist.
        </p>
      )}
      {holds?.length === 0 && <p>Es bestehen keine Löschsperren.</p>}
      {holds !== undefined && holds.length > 0 && (
        <TableScroll label="Tabelle der Löschsperren">
          <table>
            <thead>
              <tr>
                <th scope="col">Umfang</th>
                <th scope="col">Grund</th>
                <th scope="col">Vermerk</th>
                <th scope="col">Gesetzt</th>
                <th scope="col">Zustand</th>
                <th scope="col">Aktionen</th>
              </tr>
            </thead>
            <tbody>
              {holds.map((hold) => (
                <tr key={hold.id}>
                  <th scope="row">{scopeLabel(hold)}</th>
                  <td>{reasonLabel(hold.reasonKind)}</td>
                  <td>{hold.note}</td>
                  <td>
                    gesetzt am {formatDateTime(hold.setAt)} von {hold.setBy}
                  </td>
                  <td>
                    {hold.liftEffectiveAt === undefined
                      ? 'wirkt'
                      : `Aufhebung angesetzt von ${hold.liftRequestedBy ?? ''}, frühestens wirksam am ${formatDateTime(hold.liftEffectiveAt)}`}
                  </td>
                  <td>
                    {hold.liftEffectiveAt === undefined ? (
                      <button
                        type="button"
                        disabled={!renewed}
                        onClick={() => {
                          onAction({ kind: 'lift', hold });
                        }}
                      >
                        Aufheben
                      </button>
                    ) : (
                      <button
                        type="button"
                        disabled={!renewed}
                        onClick={() => {
                          onAction({ kind: 'revoke', hold });
                        }}
                      >
                        Aufhebung zurücknehmen
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </section>
  );
}

/**
 * The form „Löschsperre setzen“ (contracts/ui.md). The number is only checked for its form; the
 * page never says whether a mandate with it exists.
 *
 * @param props the properties
 * @param props.renewed whether the renewed login is valid
 * @param props.onSet sets the hold and tells whether it worked
 * @returns the form
 */
function HoldForm({
  renewed,
  onSet,
}: {
  readonly renewed: boolean;
  readonly onSet: (input: HoldInput) => Promise<boolean>;
}): React.JSX.Element {
  const id = useId();
  const [scope, setScope] = useState<HoldInput['scope']>('MANDATE');
  const [number, setNumber] = useState('');
  const [reasonKind, setReasonKind] = useState<HoldInput['reasonKind']>('TAX_AUDIT');
  const [note, setNote] = useState('');

  /**
   * Sends the form.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    const input: HoldInput =
      scope === 'INSTANCE'
        ? { scope, reasonKind, note }
        : { scope, mandateNumber: Number(number), reasonKind, note };
    if (await onSet(input)) {
      setNumber('');
      setNote('');
    }
  }

  return (
    <section aria-labelledby={`${id}-title`} className="box">
      <h2 id={`${id}-title`}>Löschsperre setzen</h2>
      <form
        method="post"
        autoComplete="off"
        onSubmit={(event) => {
          void submit(event);
        }}
      >
        <fieldset>
          <legend>Umfang</legend>
          <label>
            <input
              type="radio"
              name="scope"
              value="INSTANCE"
              checked={scope === 'INSTANCE'}
              onChange={() => {
                setScope('INSTANCE');
              }}
            />{' '}
            Ganze Instanz
          </label>{' '}
          <label>
            <input
              type="radio"
              name="scope"
              value="MANDATE"
              checked={scope === 'MANDATE'}
              onChange={() => {
                setScope('MANDATE');
              }}
            />{' '}
            Einzelnes Mandat
          </label>
        </fieldset>
        {scope === 'MANDATE' && (
          <>
            <label htmlFor={`${id}-number`}>Mandatsnummer</label>
            <input
              id={`${id}-number`}
              name="mandateNumber"
              inputMode="numeric"
              pattern="[1-9][0-9]{4}"
              maxLength={5}
              required
              autoComplete="off"
              value={number}
              onChange={(event) => {
                setNumber(event.target.value.replace(/\D/g, ''));
              }}
            />
          </>
        )}
        <label htmlFor={`${id}-reason`}>Grund</label>
        <select
          id={`${id}-reason`}
          name="reasonKind"
          value={reasonKind}
          onChange={(event) => {
            setReasonKind(event.target.value as HoldInput['reasonKind']);
          }}
        >
          {REASONS.map(([kind, label]) => (
            <option key={kind} value={kind}>
              {label}
            </option>
          ))}
        </select>
        <label htmlFor={`${id}-note`}>Vermerk</label>
        <input
          id={`${id}-note`}
          name="note"
          required
          maxLength={MAX_NOTE}
          autoComplete="off"
          aria-describedby={`${id}-note-hint ${id}-note-count`}
          value={note}
          onChange={(event) => {
            setNote(event.target.value);
          }}
        />
        <p id={`${id}-note-hint`} className="hint">
          Keine Namen oder Inhalte von Mandaten eintragen.
        </p>
        <p id={`${id}-note-count`} className="hint">
          {note.length} von {MAX_NOTE} Zeichen
        </p>
        <button type="submit" className="primary" disabled={!renewed}>
          Löschsperre setzen
        </button>
      </form>
    </section>
  );
}
