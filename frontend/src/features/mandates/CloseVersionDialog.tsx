/**
 * Dialog „Version abschließen“ (spec 020 FR-005, FR-011, contracts/ui.md): the preview of the
 * summary with the derived kind, for version 1 the day the documents were handed over (033 FR-006),
 * except for a mandate of the old system (033 FR-013), from version 2 the valid-from date, with a
 * change of the policyholder also the handover to the new one (042 FR-008), and the explicit
 * confirmation. A version without change cannot be closed. A reduction that comes too late
 * for the contribution of the year gets a note (027 FR-013), which never prevents closing.
 */
import { useEffect, useId, useState } from 'react';
import { Link } from 'react-router';
import { ApiProblem } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { Modal } from '../../shared/ui/Modal';
import {
  DETAILS_MISSING,
  DETAILS_UNREADABLE,
  useTrustedPerson,
} from '../settings/TrustedPersonContext';
import { closingHint, HANDOVER_MISSING, HandoverField, handoverProblem } from './HandoverField';
import type { Mandate } from './mandateFormValues';
import { VersionSummaryView } from './VersionSummaryView';
import {
  closeVersion,
  getContributionFloors,
  KIND_NAMES,
  versionProblemText,
  type ClosingDate,
  type ContributionFloor,
  type VersionKind,
} from './versionsApi';
import { openChange, REASON_NAMES } from './policyholderChangeApi';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface CloseVersionDialogProps {
  /** The mandate with its open version. */
  readonly mandate: Mandate;
  /** Months the valid-from date may lie in the future (FR-019), if loaded. */
  readonly maxMonths?: number;
  /** Most days between the handover of the documents and the closing (033 FR-007), if loaded. */
  readonly handoverDays?: number;
  /** Today, for the default of the valid-from date; the current day if missing. */
  readonly today?: Date;
  /**
   * Called with the mandate after closing.
   *
   * @param mandate the mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * The ISO date of a day in local time.
 *
 * @param day the day
 * @returns `YYYY-MM-DD`
 */
export function isoDay(day: Date): string {
  const month = String(day.getMonth() + 1).padStart(2, '0');
  const date = String(day.getDate()).padStart(2, '0');
  return `${String(day.getFullYear())}-${month}-${date}`;
}

/**
 * The kind a version will get (FR-009).
 *
 * @param number the number of the version
 * @param before the total at the beginning
 * @param after the total now
 * @returns the kind
 */
export function derivedKind(number: number, before: string, after: string): VersionKind {
  if (number === 1) {
    return 'NEW';
  }
  const difference = Number(after) - Number(before);
  if (difference > 0) {
    return 'INCREASE';
  }
  return difference < 0 ? 'DECREASE' : 'DATA_CHANGE';
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function CloseVersionDialog(props: CloseVersionDialogProps): React.JSX.Element {
  const { mandate, maxMonths, handoverDays, onDone, onCancel } = props;
  const dateId = useId();
  const open = mandate.openVersion;
  const number = open?.number ?? 1;
  const change = openChange(mandate);
  const asksHandover = number === 1 ? open?.takenOver !== true : change !== undefined;
  const [validFrom, setValidFrom] = useState(isoDay(props.today ?? new Date()));
  const [handedOver, setHandedOver] = useState('');
  const [handoverError, setHandoverError] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const preview = open?.preview;
  const empty =
    preview === undefined ||
    (preview.positions.length === 0 &&
      preview.groups.length === 0 &&
      preview.buildings.length === 0 &&
      preview.values.length === 0);
  const floors = useContributionFloors(mandate.id, number > 1);
  const { complete, unreadable } = useTrustedPerson();
  const detailsMissing = complete === false;
  const blocked = (number > 1 && empty) || detailsMissing;

  /**
   * The date the version closes with.
   *
   * @returns the valid-from date from version 2, the handover for version 1 or a new policyholder,
   *   or nothing for version 1 of a mandate of the old system
   */
  function closingDate(): ClosingDate {
    return {
      ...(number > 1 ? { validFrom } : {}),
      ...(asksHandover ? { documentsHandedOverOn: handedOver } : {}),
    };
  }

  /** Closes the version after the confirmation. */
  async function confirm(): Promise<void> {
    setProblem(undefined);
    if (asksHandover && handedOver === '') {
      setHandoverError(HANDOVER_MISSING);
      return;
    }
    setHandoverError(undefined);
    setSending(true);
    try {
      onDone(await closeVersion(mandate, closingDate()));
    } catch (error: unknown) {
      const refused = asksHandover ? handoverProblem(error, handoverDays) : undefined;
      if (refused !== undefined) {
        setHandoverError(refused);
        setSending(false);
        return;
      }
      const text = versionProblemText(error);
      // Both settings missing: name both (023 FR-007).
      setProblem(
        error instanceof ApiProblem && error.code === 'SETTINGS_INCOMPLETE' && detailsMissing
          ? `${text} ${unreadable ? DETAILS_UNREADABLE : DETAILS_MISSING}`
          : text,
      );
      setSending(false);
    }
  }

  const handoverField = asksHandover && (
    <HandoverField
      value={handedOver}
      hint={closingHint(handoverDays)}
      error={handoverError}
      onChange={setHandedOver}
    />
  );
  return (
    <Modal title={`Version ${String(number)} abschließen`}>
      <p>
        Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
        <strong>{policyholderName(mandate.content.policyholder)}</strong>
      </p>
      {preview !== undefined && (
        <>
          <p>
            Art:{' '}
            <strong>
              {KIND_NAMES[derivedKind(number, preview.totals.before, preview.totals.after)]}
              {change !== undefined && ', Wechsel des Versicherungsnehmers'}
            </strong>
          </p>
          <h3>Zusammenfassung</h3>
          <VersionSummaryView summary={preview} />
        </>
      )}
      {number > 1 ? (
        <>
          <label htmlFor={dateId}>Gültig ab</label>
          <input
            id={dateId}
            type="date"
            autoComplete="off"
            aria-describedby={`${dateId}-hint`}
            value={validFrom}
            onChange={(event) => {
              setValidFrom(event.target.value);
            }}
          />
          <p id={`${dateId}-hint`} className="hint">
            frühestens heute
            {maxMonths === undefined
              ? ''
              : `, höchstens ${String(maxMonths)} Monate in der Zukunft`}
            , nicht vor „gültig ab“ der vorigen Version
          </p>
          {change !== undefined && (
            <>
              <p role="note" className="notice">
                {REASON_NAMES[change.reason]} zum {formatDate(change.effectiveOn)}: Mit dem
                Abschluss löst der neue Versicherungsnehmer {change.previousPolicyholder} ab. Bitte
                ihm Versicherungsschein und Satzung aushändigen.
              </p>
              {handoverField}
            </>
          )}
          <div aria-live="polite">
            {preview !== undefined && (
              <LateReductionNote
                floors={floors}
                validFrom={validFrom}
                total={preview.totals.after}
              />
            )}
          </div>
        </>
      ) : (
        <>
          <p>
            Version 1 gilt ab dem „gültig ab“ des Mandats. Erst nach dem Abschluss zählt das Mandat
            für Beitrag und Export.
          </p>
          {handoverField}
        </>
      )}
      <p>Nach dem Abschluss ist die Version unveränderlich.</p>
      {detailsMissing && unreadable && <p role="note">{DETAILS_UNREADABLE}</p>}
      {detailsMissing && !unreadable && (
        <p role="note">
          Bitte tragen Sie zuerst Ihren Namen und Ihre Telefonnummer in den{' '}
          <Link to="/einstellungen">Einstellungen</Link> ein. Sie stehen auf dem
          Versicherungsschein; bis dahin lässt sich die Version nicht abschließen.
        </p>
      )}
      {number > 1 && empty && (
        <p role="note">
          Diese Version enthält keine Änderung. Sie kann nicht abgeschlossen, nur verworfen werden.
        </p>
      )}
      {problem !== undefined && <p role="alert">{problem}</p>}
      <div className="dialog-actions">
        <button type="button" onClick={onCancel}>
          Abbrechen
        </button>
        <button
          type="button"
          className="primary"
          disabled={blocked || sending}
          onClick={() => void confirm()}
        >
          Abschließen
        </button>
      </div>
    </Modal>
  );
}

/**
 * Loads the totals at the cutoffs once when the dialog opens. A failure leaves them empty: the note
 * is only a help and closing stays possible (027 FR-014).
 *
 * @param mandateId the mandate
 * @param needed whether the version has an own valid-from date
 * @returns the totals, empty until loaded
 */
function useContributionFloors(mandateId: string, needed: boolean): readonly ContributionFloor[] {
  const [floors, setFloors] = useState<readonly ContributionFloor[]>([]);
  useEffect(() => {
    let active = true;
    if (needed) {
      getContributionFloors(mandateId).then(
        (loaded) => {
          if (active) {
            setFloors(loaded);
          }
        },
        () => undefined,
      );
    }
    return () => {
      active = false;
    };
  }, [mandateId, needed]);
  return floors;
}

/** Properties of the note. */
interface LateReductionNoteProps {
  /** The totals at the cutoffs. */
  readonly floors: readonly ContributionFloor[];
  /** The entered valid-from date. */
  readonly validFrom: string;
  /** The total of the open version. */
  readonly total: string;
}

/**
 * Tells that the contribution of the year does not fall below the total at the cutoff, if the
 * version applies after the cutoff with a lower total (027 FR-013). ISO dates compare as text.
 *
 * @param props the properties
 * @param props.floors the totals at the cutoffs
 * @param props.validFrom the entered valid-from date
 * @param props.total the total of the open version
 * @returns the note, or nothing
 */
function LateReductionNote({
  floors,
  validFrom,
  total,
}: LateReductionNoteProps): React.JSX.Element | null {
  const floor = floors.find((year) => year.start <= validFrom && validFrom <= year.end);
  if (
    floor === undefined ||
    floor.sumAtCutoff === null ||
    validFrom <= floor.reductionCutoff ||
    Number(total) >= Number(floor.sumAtCutoff)
  ) {
    return null;
  }
  return (
    <p role="note">
      Der Beitrag für {floor.fiscalYear} sinkt durch diese Reduzierung nicht unter den Stand vom{' '}
      {formatDate(floor.reductionCutoff)}: Es zählen weiter mindestens{' '}
      {formatAmount(floor.sumAtCutoff)} €. Reduzierungen senken den Beitrag nur, wenn sie bis zum
      Stichtag gelten.
    </p>
  );
}
