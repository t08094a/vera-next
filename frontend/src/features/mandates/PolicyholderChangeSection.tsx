/**
 * Section „Wechsel des Versicherungsnehmers“ of the mandate page (042 US1, US2; contracts/ui.md):
 * every change, newest first, with its handover, the end of the period for a termination by the
 * acquirer, and the withdrawal of a change that is still open.
 */
import { useState } from 'react';
import { formatDate } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Entry } from './DetailEntry';
import { HandoverCorrectionDialog } from './HandoverCorrectionDialog';
import type { Mandate } from './mandateFormValues';
import {
  policyholderChangeable,
  policyholderChangeProblem,
  REASON_NAMES,
  withdrawPolicyholderChange,
  type PolicyholderChange,
} from './policyholderChangeApi';
import { policyholderName } from './policyholderName';

/** Properties of {@link PolicyholderChangeSection}. */
export interface PolicyholderChangeSectionProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /**
   * Called with the mandate after a step.
   *
   * @param mandate the changed mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/** Open dialog: the withdrawal, or the correction of the handover of a change. */
type Dialog = 'withdrawal' | PolicyholderChange | undefined;

/**
 * The section; nothing without any change.
 *
 * @param props the properties
 * @returns the section
 */
export function PolicyholderChangeSection(
  props: PolicyholderChangeSectionProps,
): React.JSX.Element | null {
  const { mandate, onChanged } = props;
  const [dialog, setDialog] = useState<Dialog>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const changes = [...mandate.policyholderChanges].reverse();
  if (changes.length === 0) {
    return null;
  }

  /** Withdraws the open change after the confirmation. */
  async function withdraw(): Promise<void> {
    setDialog(undefined);
    setProblem(undefined);
    try {
      onChanged(await withdrawPolicyholderChange(mandate));
    } catch (error: unknown) {
      setProblem(policyholderChangeProblem(error));
    }
  }

  return (
    <section aria-label="Wechsel des Versicherungsnehmers" className="box">
      <h2>Wechsel des Versicherungsnehmers</h2>
      {problem !== undefined && <p role="alert">{problem}</p>}
      {changes.map((change, index) => (
        <ShownChange
          key={change.versionNumber}
          change={change}
          // The period belongs to the last change only (042 FR-011).
          terminationUntil={index === 0 ? mandate.acquirerTerminationUntil : undefined}
          reduced={mandate.retentionReduced === true}
        >
          {!change.closed && policyholderChangeable(mandate) && (
            <button
              type="button"
              onClick={() => {
                setDialog('withdrawal');
              }}
            >
              Wechsel zurücknehmen …
            </button>
          )}
          {change.closed &&
            change.documentsHandedOverOn !== null &&
            change.documentsHandedOverOn !== undefined &&
            mandate.retentionReduced !== true && (
              <button
                type="button"
                aria-label={`Aushändigung von Version ${String(change.versionNumber)} berichtigen`}
                onClick={() => {
                  setDialog(change);
                }}
              >
                Aushändigung berichtigen
              </button>
            )}
        </ShownChange>
      ))}
      {dialog === 'withdrawal' && (
        <ConfirmDialog
          title="Wechsel zurücknehmen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          consequences={[
            `Der bisherige Versicherungsnehmer ${changes[0]?.previousPolicyholder ?? ''} steht wieder im Mandat, mit Adresse und Einzugsermächtigung.`,
            'Die Angaben des neuen Versicherungsnehmers werden aus dem Mandat entfernt. Die übrigen Änderungen der Version bleiben.',
          ]}
          confirmLabel="Wechsel zurücknehmen"
          onConfirm={() => void withdraw()}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog !== undefined && dialog !== 'withdrawal' && (
        <HandoverCorrectionDialog
          mandate={mandate}
          change={dialog}
          onDone={(corrected) => {
            setDialog(undefined);
            onChanged(corrected);
          }}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
    </section>
  );
}

/** Properties of {@link ShownChange}. */
interface ShownChangeProps {
  /** The change. */
  readonly change: PolicyholderChange;
  /** Last day for the receipt of a termination by the acquirer, if any. */
  readonly terminationUntil: string | null | undefined;
  /** Whether the handover was deleted after the retention period (004). */
  readonly reduced: boolean;
  /** The possible steps. */
  readonly children: React.ReactNode;
}

/**
 * One change.
 *
 * @param props the properties
 * @returns the entries
 */
function ShownChange(props: ShownChangeProps): React.JSX.Element {
  const { change, terminationUntil, reduced, children } = props;
  const { knownOn, documentsHandedOverOn } = change;
  return (
    <>
      <h3>
        {REASON_NAMES[change.reason]} zum {formatDate(change.effectiveOn)}
      </h3>
      {!change.closed && (
        <p role="note" className="notice">
          Der Wechsel gilt erst, wenn Version {change.versionNumber} abgeschlossen ist. Bis dahin
          zählt der bisherige Versicherungsnehmer für Beitrag und Export.
        </p>
      )}
      <dl className="entries">
        <Entry label="Bisheriger Versicherungsnehmer">{change.previousPolicyholder}</Entry>
        <Entry label="Version">
          {change.versionNumber}
          {change.closed ? '' : ' (in Bearbeitung)'}
        </Entry>
        {knownOn !== null && knownOn !== undefined && (
          <Entry label="Erwerber wusste davon seit">{formatDate(knownOn)}</Entry>
        )}
        {change.closed && !reduced && (
          <Entry label="Unterlagen des Wechsels ausgehändigt am">
            {documentsHandedOverOn === null || documentsHandedOverOn === undefined
              ? '–'
              : formatDate(documentsHandedOverOn)}
          </Entry>
        )}
        {terminationUntil !== null && terminationUntil !== undefined && (
          <Entry label="Kündigung durch den Erwerber möglich bis">
            {formatDate(terminationUntil)}
          </Entry>
        )}
      </dl>
      <div className="actions print-hidden">{children}</div>
    </>
  );
}
