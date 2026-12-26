/**
 * Deletion as mistaken creation (US7, FR-066, FR-067, FR-072; contracts/ui.md: Formulare).
 *
 * The confirmation names mandate number, policyholder, the deadline and the consequences;
 * "Abbrechen" is the default and the Enter key cancels. Only the explicitly labelled button
 * deletes.
 */
import { useState } from 'react';
import { apiRequest } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import type { Mandate } from './mandateFormValues';
import { problemText } from './terminationApi';
import { policyholderName } from './policyholderName';

/** Consequences of every deletion (FR-072). */
export const DELETION_CONSEQUENCES = [
  'Das Mandat wird unwiderruflich entfernt, auch die Werte im Änderungsprotokoll.',
  'Eine Wiederherstellung ist nicht möglich.',
  'Die Mandatsnummer wird nicht neu vergeben.',
] as const;

/**
 * Formats a time in German.
 *
 * @param iso the time of the server
 * @returns date and time in Europe/Berlin
 */
export function formatDeadline(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/** Properties of the dialog. */
export interface DeletionDialogProps {
  /** The mandate to delete. */
  readonly mandate: Mandate;
  /** Called after the deletion. */
  readonly onDone: () => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
  /**
   * Called if the server refuses the deletion.
   *
   * @param message the German message
   */
  readonly onProblem: (message: string) => void;
}

/**
 * The deletion dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function DeletionDialog(props: DeletionDialogProps): React.JSX.Element {
  const { mandate } = props;
  const [sending, setSending] = useState(false);

  /** Deletes after the deliberate confirmation. */
  async function confirm(): Promise<void> {
    if (sending) {
      return;
    }
    setSending(true);
    try {
      await apiRequest('POST', `/api/mandates/${encodeURIComponent(mandate.id)}/deletion`, {
        version: mandate.version,
        confirmed: true,
      });
      props.onDone();
    } catch (error: unknown) {
      props.onProblem(problemText(error));
    }
  }

  const deadline =
    mandate.deletableUntil === null || mandate.deletableUntil === undefined
      ? []
      : [`Die Löschung als Fehlanlage ist bis ${formatDeadline(mandate.deletableUntil)} möglich.`];
  return (
    <ConfirmDialog
      title="Als Fehlanlage löschen"
      mandateNumber={String(mandate.mandateNumber)}
      policyholder={policyholderName(mandate.content.policyholder)}
      consequences={[...deadline, ...DELETION_CONSEQUENCES]}
      confirmLabel="Endgültig löschen"
      onConfirm={() => void confirm()}
      onCancel={props.onCancel}
    />
  );
}
