/**
 * Field „Unterlagen ausgehändigt am“ of the dialog „Version abschließen“ (033 FR-006, FR-007,
 * FR-009; contracts/ui.md): required for version 1, checked again by the server.
 */
import { useId } from 'react';
import { ApiProblem } from '../../shared/api/client';

/** Message for a missing date. */
export const HANDOVER_MISSING = 'Bitte das Datum der Aushändigung eintragen.';

/** Name of the field in the answers of the server. */
const FIELD = 'documentsHandedOverOn';

/**
 * Describes why the server refused the date.
 *
 * @param error the error of the closing
 * @param days the most days between handover and closing, if known
 * @returns the German message, or undefined if the date was not the reason
 */
export function handoverProblem(error: unknown, days: number | undefined): string | undefined {
  const code =
    error instanceof ApiProblem
      ? error.fieldErrors.find(({ field }) => field === FIELD)?.code
      : undefined;
  switch (code) {
    case undefined:
      return undefined;
    case 'REQUIRED':
      return HANDOVER_MISSING;
    case 'DATE_RANGE':
      return days === undefined
        ? 'Das Datum darf nicht in der Zukunft und nicht zu weit zurück liegen.'
        : `Das Datum darf nicht in der Zukunft und höchstens ${daysText(days)} zurück liegen.`;
    default:
      return 'Bitte ein gültiges Datum eintragen.';
  }
}

/**
 * A number of days as text.
 *
 * @param days the number
 * @returns such as `20 Tage`
 */
function daysText(days: number): string {
  return days === 1 ? '1 Tag' : `${String(days)} Tage`;
}

/** Properties of the field. */
export interface HandoverFieldProps {
  /** The entered date, empty at the beginning: the date has no default. */
  readonly value: string;
  /** The most days between handover and closing, if loaded. */
  readonly days: number | undefined;
  /** Why the date was refused, if it was. */
  readonly error: string | undefined;
  /**
   * Called with every entered date.
   *
   * @param value the ISO date, empty while incomplete
   */
  readonly onChange: (value: string) => void;
}

/**
 * The field.
 *
 * @param props the properties
 * @returns the field
 */
export function HandoverField(props: HandoverFieldProps): React.JSX.Element {
  const { value, days, error, onChange } = props;
  const id = useId();
  return (
    <>
      <label htmlFor={id}>Unterlagen ausgehändigt am</label>
      <input
        id={id}
        type="date"
        autoComplete="off"
        required
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={error === undefined ? `${id}-hint` : `${id}-hint ${id}-error`}
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      />
      <p id={`${id}-hint`} className="hint">
        Nicht in der Zukunft
        {days === undefined ? '' : ` und höchstens ${daysText(days)} zurück`}. Nach dem Speichern
        nicht mehr änderbar.
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error" role="alert">
          {error}
        </p>
      )}
    </>
  );
}
