/**
 * Page `/verwaltung/steuersaetze`: the VAT rates that the conversion preview of opting mandates
 * offers, as kinds of rates (for example the general rate) with periods (008 FR-012, FR-013;
 * contracts/ui.md).
 *
 * A period has a first day and an optional last day; without a last day it lasts until one is
 * entered. Periods of one kind must not overlap; the server checks it and names the period.
 * Saving needs a renewed login. A change sends the version read before; if someone changed the
 * rates in the meantime, the page says so and loads the current state. The browser checks the
 * inputs only to help; the server decides. Changes appear in the change history of the page
 * „Organisation“.
 */
import { useEffect, useId, useRef, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { formatRate } from '../mandates/vatConversion';
import { AdminPage } from './AdminPage';
import { changeVatRates, getAdminVatRates, type AdminVatRates } from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Most kinds in the list (research R9). */
const MAX_KINDS = 6;

/** Most periods of one kind (research R9). */
const MAX_PERIODS = 20;

/** The inputs of one period. */
interface PeriodDraft {
  /** Stable key of the row while editing. */
  readonly key: number;
  readonly rate: string;
  readonly validFrom: string;
  readonly validUntil: string;
}

/** The inputs of one kind. */
interface KindDraft {
  /** Stable key of the group while editing. */
  readonly key: number;
  readonly label: string;
  readonly note: string;
  readonly preselected: boolean;
  readonly periods: readonly PeriodDraft[];
}

/** Text inputs of a kind. */
type KindField = 'label' | 'note';

/** Inputs of a period. */
type PeriodField = 'rate' | 'validFrom' | 'validUntil';

/** Errors of one kind: per input, for the list of periods and per period. */
interface KindErrors {
  label?: string;
  note?: string;
  periods?: string;
  rows: Record<number, Partial<Record<PeriodField, string>>>;
}

/** Errors of the form: per kind, and for the whole list. */
interface Errors {
  readonly kinds: Readonly<Record<number, KindErrors>>;
  readonly list?: string | undefined;
}

/** No errors. */
const NO_ERRORS: Errors = { kinds: {} };

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die markierten Angaben prüfen.',
  STALE_VERSION:
    'Die Umsatzsteuersätze wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** Path of a rejected input of a kind, for example `kinds[1].label` or `kinds[0].periods[2].rate`. */
const FIELD_PATH =
  /^kinds\[(\d)\]\.(label|note|preselected|periods)(?:\[(\d{1,2})\]\.(rate|validFrom|validUntil))?$/;

/**
 * Describes a rejected input.
 *
 * @param field the input
 * @param code the error code of the server
 * @returns the German message
 */
export function vatRateErrorText(field: KindField | PeriodField, code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte ausfüllen.';
    case 'INVALID_FORMAT':
      return field === 'rate'
        ? 'Bitte einen Satz wie 19 oder 5,5 angeben: höchstens zwei Stellen vor und eine nach dem Komma.'
        : 'Bitte ein gültiges Datum angeben.';
    case 'OUT_OF_RANGE':
      return field === 'rate'
        ? 'Der Satz muss mindestens 0,1 sein.'
        : 'Bitte ein Datum zwischen 01.01.1968 und 31.12.2199 angeben.';
    case 'OVERLAP':
      return 'Dieser Zeitraum überschneidet sich mit einem früheren Zeitraum dieser Satzart. Bitte beim früheren ein Ende eintragen, das vor diesem Beginn liegt.';
    case 'BEFORE_VALID_FROM':
      return 'Das Ende darf nicht vor dem Beginn liegen.';
    case 'DUPLICATE':
      return 'Diese Bezeichnung hat schon eine andere Satzart.';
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
 * Describes a rejection of the whole list or of the periods of a kind.
 *
 * @param code the error code of the server
 * @param max the most entries
 * @param what what is counted, for example „Satzarten“
 * @returns the German message
 */
function listErrorText(code: string, max: number, what: string): string {
  switch (code) {
    case 'ONE_PRESELECTED_REQUIRED':
      return 'Bitte genau eine Satzart als vorausgewählt markieren.';
    case 'TOO_MANY':
      return `Höchstens ${String(max)} ${what}.`;
    default:
      return `Bitte mindestens einen Eintrag angeben (${what}).`;
  }
}

/**
 * Today in the browser as ISO date, to mark the period that applies today.
 *
 * @returns for example `2026-12-10`
 */
function todayIso(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${String(now.getFullYear())}-${month}-${day}`;
}

/**
 * The groups of loaded kinds; rates are shown with a decimal comma.
 *
 * @param loaded the rates
 * @returns the groups
 */
function draftsOf(loaded: AdminVatRates): KindDraft[] {
  let key = 0;
  return loaded.kinds.map((kind) => ({
    key: key++,
    label: kind.label,
    note: kind.note ?? '',
    preselected: kind.preselected,
    periods: kind.periods.map((period) => ({
      key: key++,
      rate: period.rate.replace('.', ','),
      validFrom: period.validFrom,
      validUntil: period.validUntil ?? '',
    })),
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
  const [kinds, setKinds] = useState<readonly KindDraft[]>([]);
  const nextKey = useRef(1000);
  const [errors, setErrors] = useState<Errors>(NO_ERRORS);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const today = todayIso();

  useEffect(() => {
    let active = true;
    getAdminVatRates().then(
      (rates) => {
        if (active) {
          setLoaded(rates);
          setKinds(draftsOf(rates));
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
   * Gives a new key for a group or row.
   *
   * @returns the key
   */
  function newKey(): number {
    nextKey.current += 1;
    return nextKey.current;
  }

  /**
   * Changes one kind.
   *
   * @param key the kind
   * @param change the new values
   */
  function editKind(key: number, change: (kind: KindDraft) => KindDraft): void {
    setKinds((current) => current.map((kind) => (kind.key === key ? change(kind) : kind)));
  }

  /**
   * Marks one kind as preselected and the others not.
   *
   * @param key the kind
   */
  function preselect(key: number): void {
    setKinds((current) => current.map((kind) => ({ ...kind, preselected: kind.key === key })));
  }

  /** Adds a kind with one open period from today. */
  function addKind(): void {
    const key = newKey();
    const periodKey = newKey();
    setKinds((current) => [
      ...current,
      {
        key,
        label: '',
        note: '',
        preselected: current.length === 0,
        periods: [{ key: periodKey, rate: '', validFrom: today, validUntil: '' }],
      },
    ]);
  }

  /**
   * Removes a kind.
   *
   * @param key the kind
   */
  function removeKind(key: number): void {
    setKinds((current) => current.filter((kind) => kind.key !== key));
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
      setErrors(errorsOf(error, kinds));
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(refused(adminProblemText(error, OVERRIDES)));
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
        kinds: kinds.map((kind) => ({
          label: kind.label.trim(),
          note: kind.note.trim() === '' ? null : kind.note.trim(),
          preselected: kind.preselected,
          periods: kind.periods.map((period) => ({
            rate: period.rate.trim().replace(',', '.'),
            validFrom: period.validFrom,
            validUntil: period.validUntil === '' ? null : period.validUntil,
          })),
        })),
      });
      setLoaded(saved);
      setKinds(draftsOf(saved));
      setMessage(
        succeeded(
          'Die Umsatzsteuersätze wurden gespeichert. Die Vorschau bei optierenden Mandaten bietet ab sofort die heute gültigen Sätze an.',
        ),
      );
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  return (
    <AdminPage>
      <h1>Umsatzsteuersätze</h1>
      <p>
        Diese Sätze bietet VERA bei optierenden Mandaten an, um die Umsatzsteuer aus den
        Versicherungssummen herauszurechnen. Jede Satzart, zum Beispiel der allgemeine Satz, hat
        Zeiträume mit ihrem Satz. Angeboten wird je Satzart der Satz, dessen Zeitraum den heutigen
        Tag enthält. Ein Zeitraum ohne Ende gilt, bis ein Ende eingetragen wird. Die Zeiträume einer
        Satzart dürfen sich nicht überschneiden.
      </p>
      <p>
        Maßgeblich ist das Umsatzsteuergesetz: allgemeiner Satz nach § 12 Abs. 1 UStG (derzeit 19
        %), ermäßigter Satz nach § 12 Abs. 2 UStG (derzeit 7 %). Ändert der Gesetzgeber einen Satz,
        beim bisherigen Zeitraum das Ende eintragen und einen neuen Zeitraum ab dem Stichtag
        anlegen.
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
      <ResultMessage result={message} />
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
          {kinds.map((kind, index) => (
            <KindGroup
              key={kind.key}
              id={`${baseId}-${String(kind.key)}`}
              position={index + 1}
              kind={kind}
              today={today}
              errors={errors.kinds[kind.key]}
              radioName={`${baseId}-preselected`}
              removable={kinds.length > 1}
              onEdit={(change) => {
                editKind(kind.key, change);
              }}
              onNewKey={newKey}
              onPreselect={() => {
                preselect(kind.key);
              }}
              onRemove={() => {
                removeKind(kind.key);
              }}
            />
          ))}
          {errors.list !== undefined && (
            <p className="field-error" role="alert">
              {errors.list}
            </p>
          )}
          <div className="actions">
            <button type="button" onClick={addKind} disabled={kinds.length >= MAX_KINDS}>
              Satzart hinzufügen
            </button>
          </div>
          <div className="actions">
            <button
              type="submit"
              className="primary"
              disabled={!renewed || saving || kinds.length === 0}
            >
              Umsatzsteuersätze speichern
            </button>
          </div>
        </form>
      )}
    </AdminPage>
  );
}

/**
 * Assigns the field errors of the server to the groups and rows shown.
 *
 * @param error the problem of the server
 * @param kinds the groups in the order sent
 * @returns the errors
 */
function errorsOf(error: ApiProblem, kinds: readonly KindDraft[]): Errors {
  const found: Record<number, KindErrors> = {};
  let list: string | undefined;
  for (const fieldError of error.fieldErrors) {
    if (fieldError.field === 'kinds') {
      list ??= listErrorText(fieldError.code, MAX_KINDS, 'Satzarten');
      continue;
    }
    const match = FIELD_PATH.exec(fieldError.field);
    const kind = match === null ? undefined : kinds[Number(match[1])];
    if (match === null || kind === undefined) {
      continue;
    }
    const kindErrors = (found[kind.key] ??= { rows: {} });
    const [, , part, periodIndex, periodField] = match;
    if (periodField !== undefined && periodIndex !== undefined) {
      const period = kind.periods[Number(periodIndex)];
      if (period !== undefined && isPeriodField(periodField)) {
        const rowErrors = (kindErrors.rows[period.key] ??= {});
        rowErrors[periodField] ??= vatRateErrorText(periodField, fieldError.code);
      }
    } else if (part === 'periods') {
      kindErrors.periods ??= listErrorText(fieldError.code, MAX_PERIODS, 'Zeiträume');
    } else if (part === 'label' || part === 'note') {
      kindErrors[part] ??= vatRateErrorText(part, fieldError.code);
    }
  }
  return { kinds: found, list };
}

/**
 * Tells whether a part of a field path names an input of a period.
 *
 * @param value the part
 * @returns whether it is `rate`, `validFrom` or `validUntil`
 */
function isPeriodField(value: string): value is PeriodField {
  return value === 'rate' || value === 'validFrom' || value === 'validUntil';
}

/** Properties of one group of the form. */
interface KindGroupProps {
  readonly id: string;
  readonly position: number;
  readonly kind: KindDraft;
  readonly today: string;
  readonly errors: KindErrors | undefined;
  readonly radioName: string;
  readonly removable: boolean;
  readonly onEdit: (change: (kind: KindDraft) => KindDraft) => void;
  readonly onNewKey: () => number;
  readonly onPreselect: () => void;
  readonly onRemove: () => void;
}

/**
 * The inputs of one kind with its periods.
 *
 * @param props the properties
 * @param props.id the base of the ids of the inputs
 * @param props.position the number of the group, from 1
 * @param props.kind the inputs
 * @param props.today today as ISO date, to mark the period of today
 * @param props.errors the errors of the group
 * @param props.radioName the name of the radio group „vorausgewählt“
 * @param props.removable whether the group may be removed
 * @param props.onEdit called with a change of the group
 * @param props.onNewKey gives a new key for a period
 * @param props.onPreselect called when the group is marked as preselected
 * @param props.onRemove called when the group is removed
 * @returns the group
 */
function KindGroup(props: KindGroupProps): React.JSX.Element {
  const { id, kind, errors } = props;
  const name = kind.label.trim();

  /**
   * Changes one input of a period.
   *
   * @param key the period
   * @param field the input
   * @param value the new value
   */
  function editPeriod(key: number, field: PeriodField, value: string): void {
    props.onEdit((current) => ({
      ...current,
      periods: current.periods.map((period) =>
        period.key === key ? { ...period, [field]: value } : period,
      ),
    }));
  }

  /** Adds an open period from today. */
  function addPeriod(): void {
    const key = props.onNewKey();
    props.onEdit((current) => ({
      ...current,
      periods: [...current.periods, { key, rate: '', validFrom: props.today, validUntil: '' }],
    }));
  }

  /**
   * Removes a period.
   *
   * @param key the period
   */
  function removePeriod(key: number): void {
    props.onEdit((current) => ({
      ...current,
      periods: current.periods.filter((period) => period.key !== key),
    }));
  }

  return (
    <fieldset>
      <legend>
        Satzart {props.position}
        {name === '' ? '' : `: ${name}`}
      </legend>
      <TextInput
        id={`${id}-label`}
        label="Bezeichnung, zum Beispiel „Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)“"
        value={kind.label}
        maxLength={100}
        error={errors?.label}
        onChange={(value) => {
          props.onEdit((current) => ({ ...current, label: value }));
        }}
      />
      <TextInput
        id={`${id}-note`}
        label="Erläuterung, wann die Satzart gilt (freiwillig)"
        value={kind.note}
        maxLength={300}
        required={false}
        error={errors?.note}
        onChange={(value) => {
          props.onEdit((current) => ({ ...current, note: value }));
        }}
      />
      <label>
        <input
          type="radio"
          name={props.radioName}
          checked={kind.preselected}
          onChange={props.onPreselect}
        />{' '}
        In der Vorschau vorausgewählt
      </label>
      {kind.periods.map((period, index) => (
        <PeriodGroup
          key={period.key}
          id={`${id}-${String(period.key)}`}
          position={index + 1}
          period={period}
          today={props.today}
          errors={errors?.rows[period.key] ?? {}}
          removable={kind.periods.length > 1}
          onEdit={(field, value) => {
            editPeriod(period.key, field, value);
          }}
          onRemove={() => {
            removePeriod(period.key);
          }}
        />
      ))}
      {errors?.periods !== undefined && (
        <p className="field-error" role="alert">
          {errors.periods}
        </p>
      )}
      <div className="actions">
        <button type="button" onClick={addPeriod} disabled={kind.periods.length >= MAX_PERIODS}>
          Zeitraum zu Satzart {props.position} hinzufügen
        </button>
        {props.removable && (
          <button type="button" onClick={props.onRemove}>
            Satzart {props.position} entfernen
          </button>
        )}
      </div>
    </fieldset>
  );
}

/** Properties of one period. */
interface PeriodGroupProps {
  readonly id: string;
  readonly position: number;
  readonly period: PeriodDraft;
  readonly today: string;
  readonly errors: Partial<Record<PeriodField, string>>;
  readonly removable: boolean;
  readonly onEdit: (field: PeriodField, value: string) => void;
  readonly onRemove: () => void;
}

/**
 * The inputs of one period.
 *
 * @param props the properties
 * @param props.id the base of the ids of the inputs
 * @param props.position the number of the period, from 1
 * @param props.period the inputs
 * @param props.today today as ISO date
 * @param props.errors the errors per input
 * @param props.removable whether the period may be removed
 * @param props.onEdit called with input and value on a change
 * @param props.onRemove called when the period is removed
 * @returns the period
 */
function PeriodGroup(props: PeriodGroupProps): React.JSX.Element {
  const { id, period, errors } = props;
  const shown = /^\d{1,2}(,\d)?$/.test(period.rate)
    ? formatRate(period.rate.replace(',', '.'))
    : '';
  const appliesToday =
    period.validFrom !== '' &&
    period.validFrom <= props.today &&
    (period.validUntil === '' || props.today <= period.validUntil);
  return (
    <fieldset>
      <legend>
        Zeitraum {props.position}
        {shown === '' ? '' : `: ${shown}`}
        {appliesToday ? ' (gilt heute)' : ''}
      </legend>
      <TextInput
        id={`${id}-rate`}
        label="Satz in Prozent, zum Beispiel 19 oder 5,5"
        value={period.rate}
        maxLength={4}
        inputMode="decimal"
        error={errors.rate}
        onChange={(value) => {
          props.onEdit('rate', value);
        }}
      />
      <TextInput
        id={`${id}-from`}
        label="Gültig ab"
        type="date"
        value={period.validFrom}
        error={errors.validFrom}
        onChange={(value) => {
          props.onEdit('validFrom', value);
        }}
      />
      <TextInput
        id={`${id}-until`}
        label="Gültig bis (leer lassen für offenes Ende)"
        type="date"
        value={period.validUntil}
        required={false}
        error={errors.validUntil}
        onChange={(value) => {
          props.onEdit('validUntil', value);
        }}
      />
      {props.removable && (
        <button type="button" onClick={props.onRemove}>
          Zeitraum {props.position} entfernen
        </button>
      )}
    </fieldset>
  );
}

/** Properties of one input. */
interface TextInputProps {
  readonly id: string;
  readonly label: string;
  readonly value: string;
  readonly error: string | undefined;
  readonly onChange: (value: string) => void;
  readonly type?: 'text' | 'date';
  readonly maxLength?: number;
  readonly inputMode?: 'decimal';
  readonly required?: boolean;
}

/**
 * One input with label and error.
 *
 * @param props the properties
 * @param props.id the id of the input
 * @param props.label the label
 * @param props.value the value
 * @param props.error the error, if any
 * @param props.onChange called with the new value
 * @param props.type the input type, text by default
 * @param props.maxLength the longest input
 * @param props.inputMode the keyboard hint
 * @param props.required whether the input is required, by default yes
 * @returns the input
 */
function TextInput(props: TextInputProps): React.JSX.Element {
  const errorId = `${props.id}-error`;
  return (
    <div className="field">
      <label htmlFor={props.id}>{props.label}</label>
      <input
        id={props.id}
        type={props.type ?? 'text'}
        inputMode={props.inputMode}
        required={props.required ?? true}
        maxLength={props.maxLength}
        aria-invalid={props.error !== undefined}
        aria-describedby={props.error === undefined ? undefined : errorId}
        value={props.value}
        onChange={(event) => {
          props.onChange(event.target.value);
        }}
      />
      {props.error !== undefined && (
        <p id={errorId} className="field-error">
          {props.error}
        </p>
      )}
    </div>
  );
}
