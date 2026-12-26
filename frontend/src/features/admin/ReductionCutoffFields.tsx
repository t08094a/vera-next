/**
 * Fields of the cutoffs for reductions on the page of the contribution settings (027 US4; FR-006;
 * contracts/ui.md).
 *
 * The browser checks nothing here; the server decides and names the field. At least one entry
 * stays, because every fiscal year needs a cutoff.
 */
import { useId, useRef, type ChangeEvent } from 'react';

/** Most cutoffs (027 FR-006). */
const MAX_CUTOFFS = 50;

/** Names of the months, January first. */
const MONTHS = [
  'Januar',
  'Februar',
  'März',
  'April',
  'Mai',
  'Juni',
  'Juli',
  'August',
  'September',
  'Oktober',
  'November',
  'Dezember',
] as const;

/** Most days of a month. */
const DAYS = 31;

/** One cutoff in the form. */
export interface CutoffDraft {
  /** Stable key of the row while editing. */
  readonly key: number;
  /** The month, `1` to `12`. */
  readonly month: string;
  /** The day, or empty for the last day of the month. */
  readonly day: string;
  readonly validFrom: string;
  readonly validUntil: string;
  readonly note: string;
}

/** Properties of the fields. */
interface ReductionCutoffFieldsProps {
  /** The inputs. */
  readonly cutoffs: readonly CutoffDraft[];
  /** Errors: `cutoff-<key>.<field>` for one entry, `reductionCutoffs` for all. */
  readonly errors: Readonly<Record<string, string>>;
  /** Called with all inputs after a change. */
  readonly onChange: (cutoffs: readonly CutoffDraft[]) => void;
}

/**
 * The section „Stichtag für Reduzierungen“.
 *
 * @param props the properties
 * @param props.cutoffs the inputs
 * @param props.errors the errors by field
 * @param props.onChange called with all inputs after a change
 * @returns the fields
 */
export function ReductionCutoffFields({
  cutoffs,
  errors,
  onChange,
}: ReductionCutoffFieldsProps): React.JSX.Element {
  const nextKey = useRef(1000);

  /** Adds the last day of February from 1 January of the next year. */
  function add(): void {
    nextKey.current += 1;
    const validFrom = `${String(new Date().getFullYear() + 1)}-01-01`;
    onChange([
      ...cutoffs,
      { key: nextKey.current, month: '2', day: '', validFrom, validUntil: '', note: '' },
    ]);
  }

  return (
    <fieldset>
      <legend>Stichtag für Reduzierungen</legend>
      <p className="hint">
        Reduzierungen, die nach diesem Tag gelten, senken den Beitrag des laufenden
        Wirtschaftsjahres nicht. Erhöhungen zählen immer. Ein neuer Stichtag gilt ab dem
        Wirtschaftsjahr, das in seinem Zeitraum beginnt.
      </p>
      {errors.reductionCutoffs !== undefined && (
        <p className="field-error" role="alert">
          {errors.reductionCutoffs}
        </p>
      )}
      {cutoffs.map((cutoff, index) => (
        <CutoffRow
          key={cutoff.key}
          number={index + 1}
          cutoff={cutoff}
          errors={errors}
          onChange={(changed) => {
            onChange(cutoffs.map((other) => (other.key === changed.key ? changed : other)));
          }}
          onRemove={
            cutoffs.length === 1
              ? undefined
              : () => {
                  onChange(cutoffs.filter((other) => other.key !== cutoff.key));
                }
          }
        />
      ))}
      <p>
        <button type="button" onClick={add} disabled={cutoffs.length >= MAX_CUTOFFS}>
          Stichtag hinzufügen
        </button>
      </p>
    </fieldset>
  );
}

/** Properties of one entry. */
interface CutoffRowProps {
  /** The number shown. */
  readonly number: number;
  /** The inputs. */
  readonly cutoff: CutoffDraft;
  /** The errors by field. */
  readonly errors: Readonly<Record<string, string>>;
  /** Called with the changed inputs. */
  readonly onChange: (cutoff: CutoffDraft) => void;
  /** Called to remove the entry; undefined for the last one. */
  readonly onRemove: (() => void) | undefined;
}

/**
 * One cutoff.
 *
 * @param props the properties
 * @param props.number the number shown
 * @param props.cutoff the inputs
 * @param props.errors the errors by field
 * @param props.onChange called with the changed inputs
 * @param props.onRemove called to remove the entry, undefined for the last one
 * @returns the group
 */
function CutoffRow({
  number,
  cutoff,
  errors,
  onChange,
  onRemove,
}: CutoffRowProps): React.JSX.Element {
  /**
   * Handler of the input of one field.
   *
   * @param name the field
   * @returns the handler
   */
  function changed(name: Exclude<keyof CutoffDraft, 'key'>): (value: string) => void {
    return (value) => {
      onChange({ ...cutoff, [name]: value });
    };
  }

  /**
   * The properties of an input that belong to one field.
   *
   * @param name the field
   * @returns value, error and handler
   */
  function field(name: Exclude<keyof CutoffDraft, 'key'>): Omit<CutoffInputProps, 'label'> {
    return {
      value: cutoff[name],
      error: errors[`cutoff-${String(cutoff.key)}.${name}`],
      onChange: changed(name),
    };
  }

  return (
    <fieldset>
      <legend>Stichtag {number}</legend>
      <CutoffInput
        label="Monat"
        {...field('month')}
        options={MONTHS.map((month, index) => ({ value: String(index + 1), text: month }))}
      />
      <CutoffInput
        label="Tag"
        {...field('day')}
        options={[
          { value: '', text: 'letzter Tag' },
          ...Array.from({ length: DAYS }, (_, index) => ({
            value: String(index + 1),
            text: String(index + 1),
          })),
        ]}
      />
      <CutoffInput label="Gültig ab" type="date" {...field('validFrom')} />
      <CutoffInput label="Gültig bis (leer = offen)" type="date" {...field('validUntil')} />
      <CutoffInput label="Vermerk (freiwillig)" {...field('note')} />
      {onRemove !== undefined && (
        <button type="button" onClick={onRemove}>
          Stichtag {number} entfernen
        </button>
      )}
    </fieldset>
  );
}

/** Properties of an input. */
interface CutoffInputProps {
  /** The label. */
  readonly label: string;
  /** The value. */
  readonly value: string;
  /** The error, if any. */
  readonly error: string | undefined;
  /** Called with the new value. */
  readonly onChange: (value: string) => void;
  /** The input type; text by default. */
  readonly type?: 'text' | 'date';
  /** The choices; with them the input is a selection. */
  readonly options?: readonly { readonly value: string; readonly text: string }[];
}

/**
 * An input or selection with its label and error.
 *
 * @param props the properties
 * @param props.label the label
 * @param props.value the value
 * @param props.error the error, if any
 * @param props.onChange called with the new value
 * @param props.type the input type
 * @param props.options the choices of a selection
 * @returns the input
 */
function CutoffInput({
  label,
  value,
  error,
  onChange,
  type = 'text',
  options,
}: CutoffInputProps): React.JSX.Element {
  const id = useId();

  /**
   * Reports the new value.
   *
   * @param event the event of the input or selection
   */
  function report(event: ChangeEvent<HTMLInputElement | HTMLSelectElement>): void {
    onChange(event.target.value);
  }

  const shared = {
    id,
    value,
    'aria-invalid': error === undefined ? undefined : true,
    'aria-describedby': error === undefined ? undefined : `${id}-error`,
    onChange: report,
  };
  return (
    <p>
      <label htmlFor={id}>{label}</label>{' '}
      {options === undefined ? (
        <input type={type} {...shared} />
      ) : (
        <select {...shared}>
          {options.map((option) => (
            <option key={option.value} value={option.value}>
              {option.text}
            </option>
          ))}
        </select>
      )}
      {error !== undefined && (
        <span id={`${id}-error`} className="field-error" role="alert">
          {' '}
          {error}
        </span>
      )}
    </p>
  );
}
