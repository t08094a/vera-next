/**
 * Page `/verwaltung/steuersaetze`: the VAT rates that the conversion preview of opting mandates
 * offers (008 FR-012, FR-013; contracts/ui.md).
 *
 * Saving needs a renewed login. A change sends the version read before; if someone changed the
 * rates in the meantime, the page says so and loads the current state. The browser checks the
 * inputs only to help; the server decides. Changes appear in the change history of the page
 * „Organisation“.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { formatRate } from '../mandates/vatConversion';
import { AdminNav } from './AdminNav';
import { changeVatRates, getAdminVatRates, type AdminVatRates } from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Most rates in the list (research R9). */
const MAX_RATES = 6;

/** The inputs of one rate. */
interface RateDraft {
  /** Stable key of the row while editing. */
  readonly key: number;
  readonly rate: string;
  readonly label: string;
  readonly note: string;
  readonly preselected: boolean;
}

/** Names of the inputs of a rate. */
type RateField = 'rate' | 'label' | 'note';

/** Errors of the form: per row and input, and for the whole list. */
interface Errors {
  readonly rows: Readonly<Record<number, Partial<Record<RateField, string>>>>;
  readonly list?: string | undefined;
}

/** No errors. */
const NO_ERRORS: Errors = { rows: {} };

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die markierten Angaben prüfen.',
  STALE_VERSION:
    'Die Umsatzsteuersätze wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** Path of a rejected input, for example `rates[2].label`. */
const FIELD_PATH = /^rates\[(\d)\]\.(rate|label|note|preselected)$/;

/**
 * Describes a rejected input of a rate.
 *
 * @param field the input
 * @param code the error code of the server
 * @returns the German message
 */
export function rateErrorText(field: RateField, code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte ausfüllen.';
    case 'INVALID_FORMAT':
      return 'Bitte einen Satz wie 19 oder 5,5 angeben: höchstens zwei Stellen vor und eine nach dem Komma.';
    case 'OUT_OF_RANGE':
      return 'Der Satz muss mindestens 0,1 sein.';
    case 'DUPLICATE':
      return 'Dieser Satz steht schon in der Liste.';
    case 'TOO_SHORT':
      return field === 'label' ? 'Mindestens 3 Zeichen.' : 'Bitte ausfüllen.';
    case 'TOO_LONG':
      return field === 'label' ? 'Höchstens 100 Zeichen.' : 'Höchstens 300 Zeichen.';
    case 'INVALID_CHARACTERS':
      return 'Erlaubt sind Buchstaben, Ziffern, Leerzeichen und . , ; : - – & ( ) / \' " „ “ % §.';
    case 'INVALID_SPACES':
      return 'Bitte ohne Leerzeichen am Anfang oder Ende und ohne doppelte Leerzeichen.';
    default:
      return 'Bitte die Angabe prüfen.';
  }
}

/**
 * Describes a rejection of the whole list.
 *
 * @param code the error code of the server
 * @returns the German message
 */
function listErrorText(code: string): string {
  switch (code) {
    case 'ONE_PRESELECTED_REQUIRED':
      return 'Bitte genau einen Satz als vorausgewählt markieren.';
    case 'TOO_MANY':
      return `Höchstens ${String(MAX_RATES)} Sätze.`;
    default:
      return 'Bitte mindestens einen Satz angeben.';
  }
}

/**
 * The rows of loaded rates; the rate is shown with a decimal comma.
 *
 * @param loaded the rates
 * @returns the rows
 */
function draftsOf(loaded: AdminVatRates): RateDraft[] {
  return loaded.rates.map((rate, index) => ({
    key: index,
    rate: rate.rate.replace('.', ','),
    label: rate.label,
    note: rate.note ?? '',
    preselected: rate.preselected,
  }));
}

/**
 * The page of the VAT rates.
 *
 * @returns the page
 */
export function VatRatesPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const baseId = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<AdminVatRates | undefined>(undefined);
  const [rows, setRows] = useState<readonly RateDraft[]>([]);
  const [nextKey, setNextKey] = useState(100);
  const [errors, setErrors] = useState<Errors>(NO_ERRORS);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getAdminVatRates().then(
      (rates) => {
        if (active) {
          setLoaded(rates);
          setRows(draftsOf(rates));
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

  /**
   * Changes one input of a row.
   *
   * @param key the row
   * @param field the input
   * @param value the new value
   */
  function edit(key: number, field: RateField, value: string): void {
    setRows((current) =>
      current.map((row) => (row.key === key ? { ...row, [field]: value } : row)),
    );
  }

  /**
   * Marks one row as preselected and the others not.
   *
   * @param key the row
   */
  function preselect(key: number): void {
    setRows((current) => current.map((row) => ({ ...row, preselected: row.key === key })));
  }

  /** Adds an empty row. */
  function add(): void {
    setRows((current) => [
      ...current,
      { key: nextKey, rate: '', label: '', note: '', preselected: current.length === 0 },
    ]);
    setNextKey((key) => key + 1);
  }

  /**
   * Removes a row.
   *
   * @param key the row
   */
  function remove(key: number): void {
    setRows((current) => current.filter((row) => row.key !== key));
    setErrors(NO_ERRORS);
  }

  /**
   * Shows the failure of a request; conflicts load the current state.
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
    if (error instanceof ApiProblem) {
      const found: Record<number, Partial<Record<RateField, string>>> = {};
      let list: string | undefined;
      for (const fieldError of error.fieldErrors) {
        const match = FIELD_PATH.exec(fieldError.field);
        const row = match === null ? undefined : rows[Number(match[1])];
        const field = match?.[2];
        if (row !== undefined && (field === 'rate' || field === 'label' || field === 'note')) {
          const rowErrors = (found[row.key] ??= {});
          rowErrors[field] ??= rateErrorText(field, fieldError.code);
        } else if (fieldError.field === 'rates') {
          list ??= listErrorText(fieldError.code);
        }
      }
      setErrors({ rows: found, list });
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(adminProblemText(error, OVERRIDES));
  }

  /**
   * Saves the list.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    setMessage(undefined);
    setErrors(NO_ERRORS);
    setSaving(true);
    try {
      const saved = await changeVatRates({
        version: loaded.version,
        rates: rows.map((row) => ({
          rate: row.rate.trim().replace(',', '.'),
          label: row.label.trim(),
          note: row.note.trim() === '' ? null : row.note.trim(),
          preselected: row.preselected,
        })),
      });
      setLoaded(saved);
      setRows(draftsOf(saved));
      setMessage(
        'Die Umsatzsteuersätze wurden gespeichert. Die Vorschau bei optierenden Mandaten bietet ab sofort diese Sätze an.',
      );
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  return (
    <section>
      <AdminNav />
      <h1>Umsatzsteuersätze</h1>
      <p>
        Diese Sätze bietet VERA bei optierenden Mandaten an, um die Umsatzsteuer aus den
        Versicherungssummen herauszurechnen. Der vorausgewählte Satz ist der Regelfall. Maßgeblich
        ist das Umsatzsteuergesetz: allgemeiner Satz nach § 12 Abs. 1 UStG (derzeit 19 %),
        ermäßigter Satz nach § 12 Abs. 2 UStG (derzeit 7 %). Bitte die Liste nur ändern, wenn sich
        das Gesetz ändert, und jeden Satz so beschreiben, dass Vertrauenspersonen erkennen, wann er
        gilt.
      </p>
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
          Frühere Stände stehen im Änderungsverlauf der Seite{' '}
          <Link to="/verwaltung/organisation">Organisation</Link>.
        </p>
      )}
      {loaded !== undefined && loaded.lastChangedAt === undefined && (
        <p className="hint">
          Es gelten die gesetzlichen Sätze, mit denen VERA ausgeliefert wird. Sie wurden noch nicht
          geändert.
        </p>
      )}
      {message !== undefined && <p role="status">{message}</p>}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern der Umsatzsteuersätze bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {loaded !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          {rows.map((row, index) => (
            <RateRow
              key={row.key}
              id={`${baseId}-${String(row.key)}`}
              position={index + 1}
              row={row}
              errors={errors.rows[row.key] ?? {}}
              radioName={`${baseId}-preselected`}
              removable={rows.length > 1}
              onEdit={(field, value) => {
                edit(row.key, field, value);
              }}
              onPreselect={() => {
                preselect(row.key);
              }}
              onRemove={() => {
                remove(row.key);
              }}
            />
          ))}
          {errors.list !== undefined && (
            <p className="field-error" role="alert">
              {errors.list}
            </p>
          )}
          <p>
            <button type="button" onClick={add} disabled={rows.length >= MAX_RATES}>
              Satz hinzufügen
            </button>
          </p>
          <button type="submit" disabled={!renewed || saving || rows.length === 0}>
            Umsatzsteuersätze speichern
          </button>
        </form>
      )}
    </section>
  );
}

/** Properties of one row of the form. */
interface RateRowProps {
  readonly id: string;
  readonly position: number;
  readonly row: RateDraft;
  readonly errors: Partial<Record<RateField, string>>;
  readonly radioName: string;
  readonly removable: boolean;
  readonly onEdit: (field: RateField, value: string) => void;
  readonly onPreselect: () => void;
  readonly onRemove: () => void;
}

/**
 * The inputs of one rate.
 *
 * @param props the properties
 * @param props.id the base of the ids of the inputs
 * @param props.position the number of the row, from 1
 * @param props.row the inputs
 * @param props.errors the errors per input
 * @param props.radioName the name of the radio group „vorausgewählt“
 * @param props.removable whether the row may be removed
 * @param props.onEdit called with input and value on a change
 * @param props.onPreselect called when the row is marked as preselected
 * @param props.onRemove called when the row is removed
 * @returns the row
 */
function RateRow(props: RateRowProps): React.JSX.Element {
  const { id, row, errors } = props;
  const shown = /^\d{1,2}(,\d)?$/.test(row.rate) ? formatRate(row.rate.replace(',', '.')) : '';

  /**
   * One text input with label and error.
   *
   * @param field the input
   * @param label the label
   * @param options type-specific attributes
   * @param options.maxLength the longest input
   * @param options.inputMode the keyboard hint
   * @param options.required whether the input is required
   * @returns the input
   */
  function input(
    field: RateField,
    label: string,
    options: { maxLength: number; inputMode?: 'decimal'; required?: boolean },
  ): React.JSX.Element {
    const error = errors[field];
    const inputId = `${id}-${field}`;
    return (
      <p>
        <label htmlFor={inputId}>{label}</label>
        <input
          id={inputId}
          type="text"
          inputMode={options.inputMode}
          required={options.required ?? true}
          maxLength={options.maxLength}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : `${inputId}-error`}
          value={row[field]}
          onChange={(event) => {
            props.onEdit(field, event.target.value);
          }}
        />
        {error !== undefined && (
          <span id={`${inputId}-error`} className="field-error">
            {error}
          </span>
        )}
      </p>
    );
  }

  return (
    <fieldset>
      <legend>
        Satz {props.position}
        {shown === '' ? '' : `: ${shown}`}
      </legend>
      {input('rate', 'Satz in Prozent, zum Beispiel 19 oder 5,5', {
        maxLength: 4,
        inputMode: 'decimal',
      })}
      {input('label', 'Bezeichnung, zum Beispiel „Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)“', {
        maxLength: 100,
      })}
      {input('note', 'Erläuterung, wann der Satz gilt (freiwillig)', {
        maxLength: 300,
        required: false,
      })}
      <p>
        <label>
          <input
            type="radio"
            name={props.radioName}
            checked={row.preselected}
            onChange={props.onPreselect}
          />{' '}
          In der Vorschau vorausgewählt
        </label>
      </p>
      {props.removable && (
        <button type="button" onClick={props.onRemove}>
          Satz {props.position} entfernen
        </button>
      )}
    </fieldset>
  );
}
