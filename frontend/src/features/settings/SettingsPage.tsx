/**
 * Page „Einstellungen“ of a trusted person (023 FR-001 to FR-012, contracts/ui.md): her own
 * details and their history. Name and phone are required and appear on the insurance certificate
 * with mobile and e-mail; address and bank account do not. A change of the bank account needs a
 * renewed login (FR-006). Between them stand the profiles for printing and PDF (036).
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { OutputProfilesSection } from './OutputProfilesSection';
import {
  getTrustedPersonDetails,
  getTrustedPersonDetailsHistory,
  saveTrustedPersonDetails,
  type TrustedPersonDetails,
  type TrustedPersonDetailsChange,
  type TrustedPersonDetailsInput,
} from './settingsApi';
import { DETAILS_MISSING, useTrustedPerson } from './TrustedPersonContext';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Fields of the form, named like the field errors of the server. */
type Field =
  | 'name'
  | 'phone'
  | 'mobile'
  | 'email'
  | 'address.street'
  | 'address.houseNumber'
  | 'address.postalCode'
  | 'address.city'
  | 'bankAccount.accountHolder'
  | 'bankAccount.iban';

/** Label, limit, hint and kind of each field. */
interface FieldSpec {
  readonly field: Field;
  readonly label: string;
  readonly max: number;
  readonly required?: boolean;
  readonly hint?: string;
  readonly type?: 'email' | 'tel';
  readonly autoComplete: string;
}

/** Contact details; name and phone are required (FR-002). */
const CONTACT: readonly FieldSpec[] = [
  {
    field: 'name',
    label: 'Name',
    max: 200,
    required: true,
    hint: 'steht auf dem Versicherungsschein',
    autoComplete: 'name',
  },
  {
    field: 'phone',
    label: 'Telefon',
    max: 30,
    required: true,
    hint: 'steht auf dem Versicherungsschein',
    type: 'tel',
    autoComplete: 'tel',
  },
  {
    field: 'mobile',
    label: 'Mobil',
    max: 30,
    hint: 'steht auf dem Versicherungsschein, wenn ausgefüllt',
    type: 'tel',
    autoComplete: 'tel',
  },
  {
    field: 'email',
    label: 'E-Mail',
    max: 254,
    hint: 'steht auf dem Versicherungsschein, wenn ausgefüllt',
    type: 'email',
    autoComplete: 'email',
  },
];

/** The address, complete or not at all. */
const ADDRESS: readonly FieldSpec[] = [
  { field: 'address.street', label: 'Straße', max: 200, autoComplete: 'address-line1' },
  { field: 'address.houseNumber', label: 'Hausnummer', max: 20, autoComplete: 'off' },
  { field: 'address.postalCode', label: 'PLZ', max: 5, autoComplete: 'postal-code' },
  { field: 'address.city', label: 'Ort', max: 200, autoComplete: 'address-level2' },
];

/** The bank account for the collection fee, holder and IBAN together or not at all. */
const BANK: readonly FieldSpec[] = [
  { field: 'bankAccount.accountHolder', label: 'Kontoinhaber', max: 200, autoComplete: 'off' },
  { field: 'bankAccount.iban', label: 'IBAN', max: 42, autoComplete: 'off' },
];

/** All fields. */
const ALL: readonly FieldSpec[] = [...CONTACT, ...ADDRESS, ...BANK];

/** Messages of field errors by code (data-model.md). */
const CODES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  LENGTH: 'Die Eingabe ist zu lang.',
  INVALID_CHARACTERS: 'Bitte nur erlaubte Zeichen verwenden.',
  FORMAT: 'Bitte die Eingabe prüfen.',
  COUNTRY_NOT_ALLOWED: 'Das Land der IBAN ist nicht zugelassen.',
  INVALID_LENGTH: 'Die IBAN hat nicht die richtige Länge.',
  INVALID_STRUCTURE: 'Die IBAN ist nicht richtig aufgebaut.',
  INVALID_CHECKSUM: 'Die Prüfziffer der IBAN stimmt nicht.',
};

/** Messages of problems that concern no field. */
const PROBLEMS: Readonly<Record<string, string>> = {
  STALE_VERSION: 'Die Angaben wurden inzwischen geändert. Bitte laden Sie die Seite neu.',
  USAGE_LIMIT_EXCEEDED:
    'Sie haben in dieser Stunde bereits 60-mal gespeichert. Bitte versuchen Sie es später erneut.',
  REAUTHENTICATION_REQUIRED:
    'Zum Ändern der Bankverbindung melden Sie sich bitte erneut an. Danach wird gespeichert.',
  DETAILS_UNREADABLE:
    'Ihre Angaben können nicht gelesen werden, bitte wenden Sie sich an den Administrator.',
};

/** Labels of the fields in the history. */
const HISTORY_FIELDS: Readonly<Record<string, string>> = {
  name: 'Name',
  phone: 'Telefon',
  mobile: 'Mobil',
  email: 'E-Mail',
  address: 'Anschrift',
  'bankAccount.accountHolder': 'Kontoinhaber',
  'bankAccount.iban': 'IBAN',
};

/** Values as typed. */
type Values = Readonly<Record<Field, string>>;

/** Empty values. */
const EMPTY: Values = Object.fromEntries(ALL.map(({ field }) => [field, ''])) as Values;

/**
 * Groups an IBAN in blocks of four for display.
 *
 * @param iban the IBAN without spaces
 * @returns the grouped IBAN
 */
export function groupedIban(iban: string): string {
  return iban.replace(/(.{4})(?=.)/g, '$1 ');
}

/**
 * The typed values of stored details.
 *
 * @param details the details
 * @returns the values, empty for missing parts
 */
function valuesOf(details: TrustedPersonDetails): Values {
  return {
    name: details.name ?? '',
    phone: details.phone ?? '',
    mobile: details.mobile ?? '',
    email: details.email ?? '',
    'address.street': details.address?.street ?? '',
    'address.houseNumber': details.address?.houseNumber ?? '',
    'address.postalCode': details.address?.postalCode ?? '',
    'address.city': details.address?.city ?? '',
    'bankAccount.accountHolder': details.bankAccount?.accountHolder ?? '',
    'bankAccount.iban': details.bankAccount === null ? '' : groupedIban(details.bankAccount.iban),
  };
}

/**
 * A typed value, or `null` if empty.
 *
 * @param value the typed value
 * @returns the trimmed value or `null`
 */
function orNull(value: string): string | null {
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
}

/**
 * The body to send; the server checks everything (Constitution II).
 *
 * @param values the typed values
 * @param version the version read before
 * @returns the body
 */
function inputOf(values: Values, version: number): TrustedPersonDetailsInput {
  return {
    name: orNull(values.name),
    phone: orNull(values.phone),
    mobile: orNull(values.mobile),
    email: orNull(values.email),
    address: {
      street: orNull(values['address.street']),
      houseNumber: orNull(values['address.houseNumber']),
      postalCode: orNull(values['address.postalCode']),
      city: orNull(values['address.city']),
    },
    bankAccount: {
      accountHolder: orNull(values['bankAccount.accountHolder']),
      iban: orNull(values['bankAccount.iban']),
    },
    version,
  };
}

/**
 * The page.
 *
 * @returns the page
 */
export function SettingsPage(): React.JSX.Element {
  const id = useId();
  const { state, refresh: refreshSession } = useSession();
  const { refresh } = useTrustedPerson();
  const [loaded, setLoaded] = useState<TrustedPersonDetails | undefined>(undefined);
  const [values, setValues] = useState<Values>(EMPTY);
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({});
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [unreadable, setUnreadable] = useState(false);
  const [saving, setSaving] = useState(false);
  const [renewalNeeded, setRenewalNeeded] = useState(false);
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [history, setHistory] = useState<readonly TrustedPersonDetailsChange[]>([]);
  const [more, setMore] = useState(false);
  const until = validRenewal(state?.reauthenticatedUntil);

  useEffect(() => {
    let active = true;
    getTrustedPersonDetails().then(
      (found) => {
        if (active) {
          setLoaded(found);
          setValues(valuesOf(found));
        }
      },
      (error: unknown) => {
        if (!active || error instanceof SessionEndedError) {
          return;
        }
        if (error instanceof ApiProblem && error.code === 'DETAILS_UNREADABLE') {
          setUnreadable(true);
        } else {
          setMessage(refused('Die Angaben konnten nicht geladen werden.'));
        }
      },
    );
    getTrustedPersonDetailsHistory().then(
      (page) => {
        if (active) {
          setHistory(page.entries);
          setMore(page.more);
        }
      },
      () => {
        // The history stays empty; the details show the reason.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Changes one value.
   *
   * @param field the field
   * @param value the typed value
   */
  function edit(field: Field, value: string): void {
    setValues((current) => ({ ...current, [field]: value }));
  }

  /**
   * Shows why saving failed; the typed values stay in the form.
   *
   * @param error the error
   */
  function showProblem(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (!(error instanceof ApiProblem)) {
      setMessage(refused('Die Angaben konnten nicht gespeichert werden. Bitte erneut versuchen.'));
      return;
    }
    if (error.code === 'REAUTHENTICATION_REQUIRED') {
      setRenewal('none');
      setRenewalNeeded(true);
    }
    const found: Partial<Record<Field, string>> = {};
    for (const fieldError of error.fieldErrors) {
      const spec = ALL.find((candidate) => candidate.field === fieldError.field);
      if (spec !== undefined && found[spec.field] === undefined) {
        found[spec.field] = CODES[fieldError.code] ?? 'Bitte die Eingabe prüfen.';
      }
    }
    setErrors(found);
    setMessage(
      refused(
        PROBLEMS[error.code] ??
          (error.fieldErrors.length > 0
            ? 'Bitte die markierten Angaben prüfen.'
            : 'Die Angaben konnten nicht gespeichert werden. Bitte erneut versuchen.'),
      ),
    );
  }

  /** Stores the typed details. */
  async function store(): Promise<void> {
    if (loaded === undefined) {
      return;
    }
    setSaving(true);
    setErrors({});
    setMessage(undefined);
    try {
      const saved = await saveTrustedPersonDetails(inputOf(values, loaded.version));
      setLoaded(saved);
      setValues(valuesOf(saved));
      setRenewalNeeded(false);
      setMessage(succeeded('Ihre Angaben sind gespeichert.'));
      await refresh();
      const page = await getTrustedPersonDetailsHistory();
      setHistory(page.entries);
      setMore(page.more);
    } catch (error: unknown) {
      showProblem(error);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Saves the form.
   *
   * @param event the submit event
   */
  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    void store();
  }

  /** Loads the next older page of the history. */
  async function older(): Promise<void> {
    const oldest = history.at(-1);
    if (oldest === undefined) {
      return;
    }
    try {
      const page = await getTrustedPersonDetailsHistory(oldest.occurredAt);
      setHistory((current) => [...current, ...page.entries]);
      setMore(page.more);
    } catch {
      setMore(false);
    }
  }

  /**
   * One input with label, hint and field error.
   *
   * @param spec the field
   * @returns the input
   */
  function input(spec: FieldSpec): React.JSX.Element {
    const fieldId = `${id}-${spec.field}`;
    const error = errors[spec.field];
    const described = [
      spec.hint === undefined ? undefined : `${fieldId}-hint`,
      error === undefined ? undefined : `${fieldId}-error`,
    ]
      .filter((part) => part !== undefined)
      .join(' ');
    return (
      <div className="field" key={spec.field}>
        <label htmlFor={fieldId}>
          {spec.label}
          {spec.required === true ? ' *' : ''}
        </label>
        <input
          id={fieldId}
          name={spec.field}
          type={spec.type ?? 'text'}
          maxLength={spec.max}
          autoComplete={spec.autoComplete}
          aria-required={spec.required === true}
          aria-invalid={error !== undefined}
          aria-describedby={described === '' ? undefined : described}
          value={values[spec.field]}
          onChange={(event) => {
            edit(spec.field, event.target.value);
          }}
        />
        {spec.hint !== undefined && (
          <p id={`${fieldId}-hint`} className="hint">
            {spec.hint}
          </p>
        )}
        {error !== undefined && (
          <p id={`${fieldId}-error`} className="field-error">
            {error}
          </p>
        )}
      </div>
    );
  }

  return (
    <>
      <h1>Einstellungen</h1>
      <section aria-labelledby={`${id}-details`}>
        <h2 id={`${id}-details`}>Meine Angaben</h2>
        {loaded !== undefined && !loaded.complete && (
          <p role="note" className="warning">
            {DETAILS_MISSING}
          </p>
        )}
        {unreadable && <p role="alert">{PROBLEMS.DETAILS_UNREADABLE}</p>}
        <ResultMessage result={message} />
        {renewalNeeded && (
          <Renewal
            renewal={renewal}
            until={until}
            purpose="Zum Ändern der Bankverbindung bitte erneut mit Passwort und Passkey anmelden."
            onPassword={() => {
              setRenewal('password');
            }}
            onComplete={async () => {
              setRenewal('complete');
              await refreshSession();
              await store();
            }}
          />
        )}
        {loaded !== undefined && (
          <form method="post" className="box" onSubmit={submit}>
            <p className="hint">* Pflichtangabe</p>
            {CONTACT.map(input)}
            <fieldset>
              <legend>Anschrift (freiwillig)</legend>
              {ADDRESS.map(input)}
            </fieldset>
            <fieldset>
              <legend>Bankverbindung für die Einhebegebühr (freiwillig)</legend>
              <p className="hint">Zum Ändern ist eine erneute Anmeldung nötig.</p>
              {BANK.map(input)}
            </fieldset>
            {loaded.updatedAt !== null && (
              <p className="hint">Zuletzt geändert am {formatDateTime(loaded.updatedAt)}.</p>
            )}
            <button type="submit" className="primary" disabled={saving}>
              Speichern
            </button>
          </form>
        )}
      </section>
      <OutputProfilesSection />
      <section aria-labelledby={`${id}-history`}>
        <h2 id={`${id}-history`}>Verlauf</h2>
        {history.length === 0 ? (
          <p>Noch keine Änderungen.</p>
        ) : (
          <TableScroll label="Tabelle der Änderungen">
            <table>
              <thead>
                <tr>
                  <th scope="col">Zeitpunkt</th>
                  <th scope="col">Angabe</th>
                  <th scope="col">vorher</th>
                  <th scope="col">nachher</th>
                </tr>
              </thead>
              <tbody>
                {history.flatMap((entry) =>
                  entry.changes.map((change) => (
                    <tr key={`${entry.occurredAt}-${change.field}`}>
                      <td>{formatDateTime(entry.occurredAt)}</td>
                      <td>{HISTORY_FIELDS[change.field] ?? change.field}</td>
                      <td>{change.old ?? '–'}</td>
                      <td>{change.new ?? '–'}</td>
                    </tr>
                  )),
                )}
              </tbody>
            </table>
          </TableScroll>
        )}
        {more && (
          <button type="button" onClick={() => void older()}>
            Ältere Einträge anzeigen
          </button>
        )}
      </section>
    </>
  );
}
