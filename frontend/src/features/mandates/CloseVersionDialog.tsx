/**
 * Dialog „Version abschließen“ (spec 020 FR-005, FR-011, contracts/ui.md): the preview of the
 * summary with the derived kind, from version 2 the valid-from date, and the explicit
 * confirmation. A version without change cannot be closed.
 */
import { useId, useState } from 'react';
import type { Mandate } from './mandateFormValues';
import { VersionSummaryView } from './VersionSummaryView';
import { closeVersion, KIND_NAMES, versionProblemText, type VersionKind } from './versionsApi';

/** Properties of the dialog. */
export interface CloseVersionDialogProps {
  /** The mandate with its open version. */
  readonly mandate: Mandate;
  /** Months the valid-from date may lie in the future (FR-019), if loaded. */
  readonly maxMonths?: number;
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
  const { mandate, maxMonths, onDone, onCancel } = props;
  const titleId = useId();
  const dateId = useId();
  const open = mandate.openVersion;
  const number = open?.number ?? 1;
  const [validFrom, setValidFrom] = useState(isoDay(props.today ?? new Date()));
  const [sending, setSending] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const preview = open?.preview;
  const empty =
    preview === undefined ||
    (preview.positions.length === 0 &&
      preview.groups.length === 0 &&
      preview.buildings.length === 0 &&
      preview.values.length === 0);
  const blocked = number > 1 && empty;

  /** Closes the version after the confirmation. */
  async function confirm(): Promise<void> {
    setSending(true);
    setProblem(undefined);
    try {
      onDone(await closeVersion(mandate, number > 1 ? validFrom : undefined));
    } catch (error: unknown) {
      setProblem(versionProblemText(error));
      setSending(false);
    }
  }

  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>Version {number} abschließen</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{mandate.content.policyholder.name}</strong>
        </p>
        {preview !== undefined && (
          <>
            <p>
              Art:{' '}
              <strong>
                {KIND_NAMES[derivedKind(number, preview.totals.before, preview.totals.after)]}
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
          </>
        ) : (
          <p>
            Version 1 gilt ab dem „gültig ab“ des Mandats. Erst nach dem Abschluss zählt das Mandat
            für Beitrag und Export.
          </p>
        )}
        <p>Nach dem Abschluss ist die Version unveränderlich.</p>
        {blocked && (
          <p role="note">
            Diese Version enthält keine Änderung. Sie kann nicht abgeschlossen, nur verworfen
            werden.
          </p>
        )}
        {problem !== undefined && <p role="alert">{problem}</p>}
        <div className="dialog-actions">
          <button type="button" onClick={onCancel}>
            Abbrechen
          </button>
          <button type="button" disabled={blocked || sending} onClick={() => void confirm()}>
            Abschließen
          </button>
        </div>
      </div>
    </div>
  );
}
