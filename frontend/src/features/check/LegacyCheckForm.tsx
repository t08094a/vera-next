/** Form for a check code of the old system (047 US4, FR-013, FR-014; contracts/ui.md). */
import { useState, type SyntheticEvent } from 'react';
import { parseAmount } from '../../shared/format/amount';
import type { LegacyCertificate } from './checkApi';

/** Limits of the server (047 data-model.md). */
const MAX_TOTAL = 999_999_999;
const MAX_POSITIONS = 10_000;

/** Length and characters of an old check code. */
const CODE = /^[0-9A-F]{20}$/i;

/** The fields as typed. */
interface Inputs {
  readonly totalSum: string;
  readonly positionCount: string;
  readonly code: string;
}

/** What each wrong field asks for. */
type Errors = Partial<Record<keyof Inputs, string>>;

/** The fields before the first input. */
const EMPTY: Inputs = { totalSum: '', positionCount: '', code: '' };

/**
 * Reads the form.
 *
 * @param inputs the fields as typed
 * @returns the values, or what is wrong
 */
function read(inputs: Inputs): {
  readonly certificate: LegacyCertificate;
  readonly errors: Errors;
} {
  const amount = parseAmount(inputs.totalSum);
  const totalSum = amount.ok && amount.value.endsWith('.00') ? Number(amount.value) : Number.NaN;
  const count = inputs.positionCount.trim();
  const positionCount = /^\d+$/.test(count) ? Number(count) : Number.NaN;
  const code = inputs.code.replaceAll(/\s/g, '').toUpperCase();
  const errors: Errors = {
    ...(totalSum <= MAX_TOTAL
      ? {}
      : { totalSum: 'Bitte die Gesamtsumme in ganzen Euro angeben, zum Beispiel 417.000.' }),
    ...(positionCount >= 1 && positionCount <= MAX_POSITIONS
      ? {}
      : { positionCount: 'Bitte die Anzahl der Positionen angeben, zum Beispiel 37.' }),
    ...(CODE.test(code)
      ? {}
      : {
          code: 'Bitte die 20 Zeichen des Prüfcodes angeben: Ziffern und die Buchstaben A bis F.',
        }),
  };
  return { certificate: { totalSum, positionCount, code }, errors };
}

/**
 * The form.
 *
 * @param props the properties
 * @param props.busy whether a check runs
 * @param props.onCheck called with complete values
 * @returns the form
 */
export function LegacyCheckForm({
  busy,
  onCheck,
}: {
  readonly busy: boolean;
  readonly onCheck: (certificate: LegacyCertificate) => void;
}): React.JSX.Element {
  const [inputs, setInputs] = useState<Inputs>(EMPTY);
  const [errors, setErrors] = useState<Errors>({});

  /**
   * Checks the fields and hands complete values on; the server checks again.
   *
   * @param event the submit event
   */
  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    const { certificate, errors: found } = read(inputs);
    setErrors(found);
    if (Object.keys(found).length === 0 && !busy) {
      onCheck(certificate);
    }
  }

  /**
   * A field with label and error.
   *
   * @param name the field
   * @param label its label
   * @param numeric whether a phone shows digits only
   * @returns the field
   */
  function field(name: keyof Inputs, label: string, numeric: boolean): React.JSX.Element {
    const id = `legacy-${name}`;
    const error = errors[name];
    return (
      <div className="field">
        <label htmlFor={id}>{label}</label>
        <input
          id={id}
          value={inputs[name]}
          inputMode={numeric ? 'decimal' : 'text'}
          autoComplete="off"
          autoCapitalize="characters"
          spellCheck={false}
          maxLength={40}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : `${id}-error`}
          onChange={(event) => {
            setInputs({ ...inputs, [name]: event.target.value });
          }}
        />
        {error !== undefined && (
          <p id={`${id}-error`} role="alert" className="field-error">
            {error}
          </p>
        )}
      </div>
    );
  }

  return (
    <form className="box" noValidate onSubmit={submit} aria-labelledby="legacy-heading">
      <h2 id="legacy-heading">Prüfcode aus dem Altsystem</h2>
      <p className="hint">
        Anzahl und Prüfcode stehen in der Fußzeile des alten Ausdrucks, die Gesamtsumme auf Seite 1.
      </p>
      {field('totalSum', 'Gesamtsumme in Euro', true)}
      {field('positionCount', 'Anzahl der Positionen', true)}
      {field('code', 'Prüfcode', false)}
      <div className="actions">
        <button type="submit" aria-disabled={busy}>
          Alten Prüfcode prüfen
        </button>
      </div>
    </form>
  );
}
