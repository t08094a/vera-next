/**
 * Form of a mandate, used for creation and later for changes (contracts/ui.md: Formulare;
 * FR-016, FR-017, FR-022, FR-032, FR-070).
 *
 * Every field has `autocomplete="off"`; required fields are marked. Errors of the server appear at
 * their field and the typed values stay. The browser checks what it must convert (amounts) and,
 * since 007, the IBAN with the rules of the server (007 FR-002, FR-004, FR-005); all other rules are
 * checked by the server only.
 *
 * Since 008 the field "Optierend" has an explanation, and when a stored mandate is set to "Ja",
 * a preview offers the sums without VAT (008 FR-002 to FR-011).
 *
 * Since 033 only the change of a stored mandate has insured sums; the handover of the documents
 * belongs to the closing of version 1 (033 FR-001, FR-005).
 *
 * Since 042 the change of the policyholder uses only the fields of person, address and direct debit
 * (042 FR-003).
 */
import {
  Fragment,
  useEffect,
  useId,
  useLayoutEffect,
  useRef,
  useState,
  type ReactNode,
  type SyntheticEvent,
} from 'react';
import { SessionEndedError, type FieldError } from '../../shared/api/client';
import { formatAmount, parseAmount } from '../../shared/format/amount';
import { checkIban, formatIbanInput, normalizeIban } from '../../shared/format/iban';
import { errorOf, ibanMessage } from './fieldMessages';
import { BankInfo } from '../../shared/banking/BankInfo';
import { lookupBank } from '../../shared/banking/bankDirectoryApi';
import { useBankDirectory } from '../../shared/banking/useBankDirectory';
import { convertHarvests, convertSums, type PositionAmount, type VatRate } from './vatConversion';
import { getVatRates } from './vatRatesApi';
import { getSumLimits } from './sumLimitsApi';
import {
  cappedHint,
  clearanceCap,
  precautionarySuggestion,
  sumLimitHints,
  type ApiSums,
  type PrecautionarySuggestion,
} from './sumLimits';
import { VatConversionPreview } from './VatConversionPreview';
import { VatExplanation } from './VatExplanation';
import { DraftDifference } from '../drafts/DraftDifference';
import {
  DEAD_STOCK_FIELDS,
  DEAD_STOCK_GROUP,
  deadStockSubtotal,
  isPositionSum,
  sumLabel,
} from './sumGroups';
import {
  EMPTY_VALUES,
  SUM_FIELDS,
  toInput,
  toHolderInput,
  toNewInput,
  type HolderInput,
  type MandateFormValues,
  type MandateInput,
  type NewMandateInput,
  type SumField,
  type VatChoice,
} from './mandateFormValues';
import './mandatePages.css';

/** Properties of the form for creation and change. */
interface CommonFormProps {
  /** Values to start with; an empty form with direct debit "Ja" if missing. */
  readonly initial?: MandateFormValues;
  /** Label of the submit button. */
  readonly submitLabel: string;
  /** Field errors of the last answer of the server. */
  readonly serverErrors: readonly FieldError[];
  /**
   * Fields that need an open version of the insurance certificate (spec 020 FR-003, FR-004):
   * without one, name, public note, single values 5 to 7, „Optierend“ and „gewerblich“ are read
   * only; the valid-from date only while version 1 is open. Missing on creation.
   */
  readonly locked?: { readonly certificate: boolean; readonly validFrom: boolean };
  /**
   * Reports the values after every change, for the draft (025 FR-002).
   *
   * @param values the raw values of the form
   */
  readonly onValuesChange?: (values: MandateFormValues) => void;
  /** Saved value per draft field that differs from a continued draft (025 FR-008). */
  readonly savedHints?: Readonly<Record<string, string>>;
}

/** Properties of the creation form, without insured sums (033 FR-001). */
interface CreationFormProps extends CommonFormProps {
  /** No stored mandate yet. */
  readonly stored?: undefined;
  /** All fields of a mandate. */
  readonly lead?: undefined;
  /**
   * Sends the input; the form is locked until the promise settles.
   *
   * @param input the converted input
   */
  readonly onSubmit: (input: NewMandateInput) => Promise<void>;
}

/** Properties of the form that changes a stored mandate. */
interface ChangeFormProps extends CommonFormProps {
  /** All fields of a mandate. */
  readonly lead?: undefined;
  /** The stored mandate; enables the sums and the conversion preview (008 FR-004). */
  readonly stored: StoredMandate;
  /**
   * Sends the input; the form is locked until the promise settles.
   *
   * @param input the converted input
   * @param positionsVatRate the rate the positions are converted with, if the user applied the
   *   conversion to optierend and the mandate has positions (010 FR-030)
   */
  readonly onSubmit: (input: MandateInput, positionsVatRate?: string) => Promise<void>;
}

/** Properties of the form for a new policyholder: only person, address and direct debit (042). */
interface HolderFormProps extends CommonFormProps {
  /** The new policyholder is not stored yet. */
  readonly stored?: undefined;
  /** The fields of the change itself, shown first. */
  readonly lead: Exclude<ReactNode, undefined>;
  /**
   * Sends the input; the form is locked until the promise settles.
   *
   * @param input the converted input
   */
  readonly onSubmit: (input: HolderInput) => Promise<void>;
}

/** Properties of the form. */
export type MandateFormProps = CreationFormProps | ChangeFormProps | HolderFormProps;

/** Fields of the insurance certificate besides positions, groups and buildings (020 FR-003). */
const CERTIFICATE_PATHS: readonly string[] = [
  'policyholder.company',
  'policyholder.firstName',
  'policyholder.lastName',
  'publicNote',
  'vatDeductible',
  'commercialOperation',
  'insuredSums.precautionaryCover',
  'insuredSums.fireBrigadeCosts',
  'insuredSums.clearanceAndSalvageCosts',
];

/** What the conversion preview needs from the stored mandate. */
export interface StoredMandate {
  readonly mandateNumber: number;
  readonly policyholderName: string;
  /** Day shown on the print sheet; today if missing. */
  readonly today?: Date;
  /** The stored positions; their amounts are converted with the sums (010 FR-030). */
  readonly positions?: readonly PositionAmount[];
}

/** No positions. */
const NO_POSITIONS: readonly PositionAmount[] = [];

/** No differences to a continued draft. */
const NO_HINTS: Readonly<Record<string, string>> = {};

/** Text fields of the form with label, API path and limits. */
interface TextField {
  readonly key: Exclude<
    keyof MandateFormValues,
    'directDebit' | 'vatDeductible' | 'commercialOperation' | 'sums'
  >;
  readonly path: string;
  readonly label: string;
  readonly required?: boolean;
  readonly maxLength?: number;
  readonly type?: 'text' | 'email' | 'tel' | 'date';
  readonly inputMode?: 'numeric' | 'tel' | 'email';
  readonly hint?: string;
}

const POLICYHOLDER: readonly TextField[] = [
  { key: 'company', path: 'policyholder.company', label: 'Firma', maxLength: 200 },
  { key: 'firstName', path: 'policyholder.firstName', label: 'Vorname', maxLength: 200 },
  { key: 'lastName', path: 'policyholder.lastName', label: 'Nachname', maxLength: 200 },
  {
    key: 'phone',
    path: 'policyholder.contact.phone',
    label: 'Telefon',
    maxLength: 30,
    type: 'tel',
  },
  {
    key: 'mobile',
    path: 'policyholder.contact.mobile',
    label: 'Mobiltelefon',
    maxLength: 30,
    type: 'tel',
  },
  {
    key: 'email',
    path: 'policyholder.contact.email',
    label: 'E-Mail',
    maxLength: 254,
    type: 'email',
  },
];

const ADDRESS: readonly TextField[] = [
  { key: 'street', path: 'address.street', label: 'Straße', required: true, maxLength: 200 },
  {
    key: 'houseNumber',
    path: 'address.houseNumber',
    label: 'Hausnummer',
    required: true,
    maxLength: 20,
  },
  {
    key: 'postalCode',
    path: 'address.postalCode',
    label: 'Postleitzahl',
    required: true,
    maxLength: 5,
    inputMode: 'numeric',
  },
  { key: 'city', path: 'address.city', label: 'Ort', required: true, maxLength: 200 },
];

const BANK: readonly TextField[] = [
  {
    key: 'accountHolder',
    path: 'bankAccount.accountHolder',
    label: 'Kontoinhaber',
    required: true,
    maxLength: 200,
  },
  { key: 'iban', path: 'bankAccount.iban', label: 'IBAN', required: true, maxLength: 42 },
];

const DATES: readonly TextField[] = [
  { key: 'validFrom', path: 'validFrom', label: 'Gültig ab', required: true, type: 'date' },
  { key: 'memberSince', path: 'memberSince', label: 'Mitglied seit', type: 'date' },
];

/**
 * The mandate form.
 *
 * @param props the properties
 * @returns the form
 */
export function MandateForm(props: MandateFormProps): React.JSX.Element {
  const [values, setValues] = useState<MandateFormValues>(props.initial ?? EMPTY_VALUES);
  const { onValuesChange } = props;
  useEffect(() => {
    onValuesChange?.(values);
  }, [values, onValuesChange]);
  const hints = props.savedHints ?? NO_HINTS;
  const lockedPaths = new Set<string>([
    ...(props.locked?.certificate === true ? CERTIFICATE_PATHS : []),
    ...(props.locked?.validFrom === true ? ['validFrom'] : []),
  ]);
  const certificateLocked = props.locked?.certificate === true;
  const [localErrors, setLocalErrors] = useState<readonly FieldError[]>([]);
  const [sending, setSending] = useState(false);
  const [ibanError, setIbanError] = useState<string | undefined>(undefined);
  const ibanInput = useRef<HTMLInputElement>(null);
  const ibanCaret = useRef<number | null>(null);
  const bankDirectory = useBankDirectory(values.directDebit);
  const errors = localErrors.length > 0 ? localErrors : props.serverErrors;
  const storedBankAccount = props.initial?.directDebit === true;
  const [sumsBeforeConversion, setSumsBeforeConversion] = useState<
    MandateFormValues['sums'] | undefined
  >(undefined);
  const [vatRates, setVatRates] = useState<readonly VatRate[] | undefined>(undefined);
  const [vatRatesFailed, setVatRatesFailed] = useState(false);
  const [vatRate, setVatRate] = useState<string | undefined>(undefined);
  const [maxPercent, setMaxPercent] = useState<string | undefined>(undefined);
  const [limitsFailed, setLimitsFailed] = useState(false);
  const [cappedAt, setCappedAt] = useState<string | undefined>(undefined);
  const [suggestion, setSuggestion] = useState<PrecautionarySuggestion | undefined>(undefined);
  const storedVat = props.initial?.vatDeductible;
  const optierend = values.vatDeductible === 'true';
  const positions = props.stored?.positions ?? NO_POSITIONS;
  const changing = props.stored !== undefined;
  const conversionOffered = props.stored !== undefined && storedVat !== 'true' && optierend;
  const optionRevoked = props.stored !== undefined && storedVat === 'true' && !optierend;
  const limitHints = sumLimitHints(readableSums(values.sums), maxPercent, 'form');
  const conversionRows =
    conversionOffered && vatRate !== undefined
      ? convertSums(sumsBeforeConversion ?? values.sums, vatRate, positions)
      : [];

  useEffect(() => {
    // The rates are loaded once, when the preview is needed (008 FR-012).
    if (!conversionOffered || vatRates !== undefined) {
      return undefined;
    }
    let active = true;
    getVatRates().then(
      (loaded) => {
        if (active) {
          setVatRates(loaded.rates);
          setVatRate((loaded.rates.find((rate) => rate.preselected) ?? loaded.rates[0])?.rate);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setVatRatesFailed(true);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [conversionOffered, vatRates]);

  useEffect(() => {
    // The highest share of the clearance costs is loaded once; on opening, a value above the
    // highest amount is lowered at once (013 FR-005, edge cases; research R7, R9). A new mandate has
    // no sums to check (033 FR-001).
    if (!changing) {
      return undefined;
    }
    let active = true;
    getSumLimits().then(
      (loaded) => {
        if (active) {
          setMaxPercent(loaded.clearanceMaxPercent);
          setValues((current) => capped(current, loaded.clearanceMaxPercent, certificateLocked));
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setLimitsFailed(true);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [certificateLocked, changing]);

  /**
   * Sets the clearance costs to the highest amount if they are above it (013 FR-005) and
   * remembers that, for the hint.
   *
   * @param current the form values
   * @param percent the highest share
   * @param locked whether the single values are read only without open version (020 FR-004);
   *   they then stay as stored
   * @returns the values, with the highest amount if it was exceeded
   */
  function capped(
    current: MandateFormValues,
    percent: string | undefined,
    locked: boolean,
  ): MandateFormValues {
    if (percent === undefined || locked) {
      return current;
    }
    const sums = readableSums(current.sums);
    const cap = clearanceCap(sums, percent);
    const clearance = sums.clearanceAndSalvageCosts;
    if (cap === undefined || clearance === undefined || !isAbove(clearance, cap)) {
      return current;
    }
    setCappedAt(cap);
    return {
      ...current,
      sums: { ...current.sums, clearanceAndSalvageCosts: formatAmount(cap) },
    };
  }

  /** Lowers the clearance costs to the highest amount after a sum field was left (research R7). */
  function applyCap(): void {
    setValues((current) => capped(current, maxPercent, certificateLocked));
  }

  /** Shows the suggestion for the precaution (013 FR-009). */
  function suggestPrecaution(): void {
    setSuggestion(precautionarySuggestion(readableSums(values.sums)));
  }

  /** Puts the suggested precaution into its field; saved only with the form (013 FR-009). */
  function takeSuggestion(): void {
    if (suggestion !== undefined) {
      setSum('precautionaryCover', formatAmount(suggestion.precaution));
      setSuggestion(undefined);
    }
  }

  /**
   * Puts the converted amounts into the sum fields (008 FR-007); unreadable ones stay. The base
   * is always the sums before the first conversion, so applying twice does not convert twice.
   *
   * @param rate the VAT rate as the API carries it
   */
  function applyConversion(rate: string): void {
    const base = sumsBeforeConversion ?? values.sums;
    const converted = { ...base };
    for (const row of convertSums(base, rate, positions)) {
      if (row.after !== undefined) {
        converted[row.field] = formatAmount(row.after);
      }
    }
    setSumsBeforeConversion(base);
    setValues((current) => ({ ...current, sums: converted }));
  }

  /**
   * Chooses another rate; converted amounts already in the form follow it.
   *
   * @param rate the VAT rate as the API carries it
   */
  function changeVatRate(rate: string): void {
    setVatRate(rate);
    if (sumsBeforeConversion !== undefined) {
      applyConversion(rate);
    }
  }

  /** Puts the amounts from before the conversion back (008 FR-008). */
  function undoConversion(): void {
    if (sumsBeforeConversion !== undefined) {
      const before = sumsBeforeConversion;
      setValues((current) => ({ ...current, sums: before }));
      setSumsBeforeConversion(undefined);
    }
  }

  useLayoutEffect(() => {
    // Puts the caret back where it was before grouping (007 research R11).
    if (ibanCaret.current !== null && ibanInput.current !== null) {
      ibanInput.current.setSelectionRange(ibanCaret.current, ibanCaret.current);
      ibanCaret.current = null;
    }
  }, [values.iban]);

  /**
   * Checks the typed IBAN as the server would (007 FR-004).
   *
   * @returns the message of the first violated rule, or undefined if valid or empty
   */
  function ibanProblem(): string | undefined {
    if (normalizeIban(values.iban) === '') {
      return undefined;
    }
    const check = checkIban(values.iban);
    return check.valid ? undefined : ibanMessage(check);
  }

  /**
   * Changes one text field.
   *
   * @param key the field
   * @param value the new value
   */
  function setText(key: TextField['key'], value: string): void {
    setValues((current) => ({ ...current, [key]: value }));
  }

  /**
   * Changes one insured sum.
   *
   * @param field the sum
   * @param value the new value
   */
  function setSum(field: SumField, value: string): void {
    setValues((current) => ({ ...current, sums: { ...current.sums, [field]: value } }));
  }

  /**
   * Converts and sends the form.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    const problem = values.directDebit ? ibanProblem() : undefined;
    if (problem !== undefined) {
      setIbanError(problem);
      ibanInput.current?.focus();
      return;
    }
    if (props.lead !== undefined) {
      const { onSubmit } = props;
      await locked(() => onSubmit(toHolderInput(values)));
      return;
    }
    if (props.stored === undefined) {
      const { onSubmit } = props;
      await locked(() => onSubmit(toNewInput(values)));
      return;
    }
    const checked = capped(values, maxPercent, certificateLocked);
    if (checked !== values) {
      setValues(checked);
    }
    const conversion = toInput(checked);
    if (!conversion.ok) {
      setLocalErrors(conversion.errors);
      return;
    }
    setLocalErrors([]);
    const convertsPositions =
      conversionOffered && sumsBeforeConversion !== undefined && positions.length > 0;
    const { onSubmit } = props;
    await locked(() => onSubmit(conversion.input, convertsPositions ? vatRate : undefined));
  }

  /**
   * Locks the form while it is sent.
   *
   * @param send sends the input
   */
  async function locked(send: () => Promise<void>): Promise<void> {
    setSending(true);
    try {
      await send();
    } finally {
      setSending(false);
    }
  }

  /**
   * Renders the IBAN field: groups of four while typing, state below the field, errors only after
   * leaving the field or on saving (007 FR-004, FR-005, contracts/ui.md).
   *
   * @param field the field
   * @returns the field
   */
  function iban(field: TextField): ReactNode {
    const typed = normalizeIban(values.iban);
    const valid = typed !== '' && checkIban(typed).valid;
    const bank =
      valid && bankDirectory !== undefined ? lookupBank(bankDirectory, typed) : undefined;
    return (
      <Field
        key={field.key}
        label={field.label}
        required={field.required}
        hint={valid ? 'IBAN gültig' : undefined}
        error={ibanError ?? errorOf(errors, field.path)}
        saved={hints[field.key]}
        after={<div aria-live="polite">{bank !== undefined && <BankInfo lookup={bank} />}</div>}
      >
        {(id, describedBy) => (
          <input
            id={id}
            ref={ibanInput}
            name={field.key}
            type="text"
            autoComplete="off"
            autoCapitalize="characters"
            spellCheck={false}
            maxLength={field.maxLength}
            aria-required={field.required}
            aria-invalid={describedBy.includes('error')}
            aria-describedby={describedBy}
            value={values.iban}
            onChange={(event) => {
              const formatted = formatIbanInput(
                event.target.value,
                event.target.selectionStart ?? event.target.value.length,
              );
              ibanCaret.current = formatted.caret;
              setIbanError(undefined);
              setText('iban', formatted.value);
            }}
            onBlur={() => {
              setIbanError(ibanProblem());
            }}
          />
        )}
      </Field>
    );
  }

  /**
   * Renders a text field.
   *
   * @param field the field
   * @returns the field
   */
  function text(field: TextField): ReactNode {
    if (field.key === 'iban') {
      return iban(field);
    }
    return (
      <Field
        key={field.key}
        label={field.label}
        required={field.required}
        hint={field.hint}
        error={errorOf(errors, field.path)}
        saved={hints[field.key]}
      >
        {(id, describedBy) => (
          <input
            id={id}
            name={field.key}
            type={field.type ?? 'text'}
            autoComplete="off"
            maxLength={field.maxLength}
            inputMode={field.inputMode}
            aria-required={field.required}
            aria-invalid={describedBy.includes('error')}
            aria-describedby={describedBy}
            readOnly={lockedPaths.has(field.path)}
            value={values[field.key]}
            onChange={(event) => {
              setText(field.key, event.target.value);
            }}
          />
        )}
      </Field>
    );
  }

  /**
   * Hints of the check limits below a sum field (013 FR-002 to FR-006, contracts/ui.md).
   *
   * @param field the sum
   * @returns the hint, or undefined
   */
  function limitNote(field: SumField): ReactNode {
    let text: string | undefined;
    if (
      field === 'clearanceAndSalvageCosts' &&
      cappedAt !== undefined &&
      maxPercent !== undefined
    ) {
      text = cappedHint(cappedAt, maxPercent);
    } else if (field === 'clearanceAndSalvageCosts' && limitsFailed) {
      text = 'Höchstanteil der Aufräumungskosten nicht geladen; der Server prüft beim Speichern.';
    }
    const hint = text ?? limitHints[field];
    return hint === undefined ? undefined : (
      <p className="hint limit-hint" role="note">
        {hint}
      </p>
    );
  }

  /**
   * The button for the suggestion of the precaution and the suggestion (013 FR-009).
   *
   * @returns the block
   */
  function precautionBlock(): React.JSX.Element {
    const possible = precautionarySuggestion(readableSums(values.sums)) !== undefined;
    return (
      <div className="precaution-suggestion">
        <button type="button" onClick={suggestPrecaution} disabled={!possible || certificateLocked}>
          Vorsorge vorschlagen
        </button>
        {suggestion !== undefined && (
          <p role="status">
            Vorschlag: {formatAmount(suggestion.precaution)} € (Gesamtsumme{' '}
            {formatAmount(suggestion.total)} €){' '}
            <button type="button" onClick={takeSuggestion}>
              Übernehmen
            </button>
          </p>
        )}
      </div>
    );
  }

  return (
    <form
      method="post"
      className="mandate-form"
      autoComplete="off"
      noValidate
      onSubmit={(event) => void submit(event)}
    >
      <p className="hint">Mit * gekennzeichnete Felder sind Pflichtangaben.</p>
      {certificateLocked && (
        <p className="notice" role="note">
          Keine Version des Versicherungsscheins in Bearbeitung: Firma, Vorname, Nachname, Bemerkung
          (öffentlich), die Einzelwerte 5 bis 7, „Optierend“ und „gewerblich“ sind nur lesbar. Zum
          Ändern auf der Mandatsseite „Versicherungsschein aktualisieren“ wählen. Anschrift,
          Kontakt, Bankverbindung und die übrigen Stammdaten lassen sich jederzeit ändern.
        </p>
      )}
      {props.lead}
      <fieldset aria-describedby="policyholder-hint">
        <legend>
          {props.lead === undefined ? 'Versicherungsnehmer' : 'Neuer Versicherungsnehmer'}
        </legend>
        <p id="policyholder-hint" className="hint">
          Firma oder Nachname ist Pflicht.
        </p>
        {POLICYHOLDER.map(text)}
      </fieldset>
      <fieldset>
        <legend>Adresse</legend>
        {ADDRESS.map(text)}
      </fieldset>
      <fieldset
        aria-describedby={
          errorOf(errors, 'bankAccount') === undefined ? undefined : 'bankAccount-error'
        }
      >
        <legend>Einzugsermächtigung *</legend>
        <label>
          <input
            type="radio"
            name="directDebit"
            checked={values.directDebit}
            onChange={() => {
              setValues((current) => ({ ...current, directDebit: true }));
            }}
          />
          Ja
        </label>
        <label>
          <input
            type="radio"
            name="directDebit"
            checked={!values.directDebit}
            onChange={() => {
              setValues((current) => ({ ...current, directDebit: false }));
            }}
          />
          Nein
        </label>
        {hints.directDebit !== undefined && (
          <DraftDifference id="directDebit-saved" saved={hints.directDebit} />
        )}
        {errorOf(errors, 'bankAccount') !== undefined && (
          <p id="bankAccount-error" className="field-error">
            {errorOf(errors, 'bankAccount')}
          </p>
        )}
        {values.directDebit
          ? BANK.map(text)
          : storedBankAccount && (
              <p className="hint">
                Die gespeicherte Bankverbindung wird beim Speichern aus dem Mandat entfernt.
              </p>
            )}
      </fieldset>
      {props.lead === undefined && (
        <>
          <fieldset>
            <legend>Daten</legend>
            {DATES.map(text)}
          </fieldset>
          <fieldset>
            <legend>Bemerkungen und Steuer</legend>
            <Field
              label="Bemerkung (öffentlich)"
              error={errorOf(errors, 'publicNote')}
              saved={hints.publicNote}
            >
              {(id, describedBy) => (
                <textarea
                  id={id}
                  name="publicNote"
                  autoComplete="off"
                  maxLength={2000}
                  aria-invalid={describedBy.includes('error')}
                  aria-describedby={describedBy}
                  readOnly={certificateLocked}
                  value={values.publicNote}
                  onChange={(event) => {
                    setText('publicNote', event.target.value);
                  }}
                />
              )}
            </Field>
            <Field
              label="Bemerkung (intern)"
              error={errorOf(errors, 'internalNote')}
              saved={hints.internalNote}
            >
              {(id, describedBy) => (
                <textarea
                  id={id}
                  name="internalNote"
                  autoComplete="off"
                  maxLength={2000}
                  aria-invalid={describedBy.includes('error')}
                  aria-describedby={describedBy}
                  value={values.internalNote}
                  onChange={(event) => {
                    setText('internalNote', event.target.value);
                  }}
                />
              )}
            </Field>
            <Field
              label="Optierend"
              hint="Ja: Die Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar."
              saved={vatHint(hints.vatDeductible)}
              after={
                <>
                  <VatExplanation />
                  {optionRevoked && (
                    <p className="hint" role="status">
                      Nicht mehr optierend: Die Summen außer Häuslichem Inventar gelten wieder mit
                      Umsatzsteuer. VERA rechnet sie nicht um; bitte prüfen und anpassen.
                    </p>
                  )}
                </>
              }
            >
              {(id, describedBy) => (
                <select
                  id={id}
                  name="vatDeductible"
                  autoComplete="off"
                  aria-describedby={describedBy}
                  disabled={certificateLocked}
                  value={values.vatDeductible}
                  onChange={(event) => {
                    setValues((current) => ({
                      ...current,
                      vatDeductible: event.target.value as VatChoice,
                    }));
                  }}
                >
                  <option value="">keine Angabe</option>
                  <option value="true">Ja</option>
                  <option value="false">Nein</option>
                </select>
              )}
            </Field>
            <Field
              label="Versicherungsbetrieb ist gewerblich"
              hint="Ja: Einzelstücke über der Wertgrenze in 2c werden jährlich abgeschrieben."
              saved={hints.commercialOperation}
            >
              {(id, describedBy) => (
                <select
                  id={id}
                  name="commercialOperation"
                  autoComplete="off"
                  aria-describedby={describedBy}
                  disabled={certificateLocked}
                  value={values.commercialOperation ? 'true' : 'false'}
                  onChange={(event) => {
                    setValues((current) => ({
                      ...current,
                      commercialOperation: event.target.value === 'true',
                    }));
                  }}
                >
                  <option value="false">Nein</option>
                  <option value="true">Ja</option>
                </select>
              )}
            </Field>
          </fieldset>
        </>
      )}
      {conversionOffered && vatRates === undefined && (
        <p role={vatRatesFailed ? 'alert' : 'status'}>
          {vatRatesFailed
            ? 'Die Umsatzsteuersätze konnten nicht geladen werden. Die Vorschau ist nicht möglich; bitte später erneut versuchen.'
            : 'Umsatzsteuersätze werden geladen …'}
        </p>
      )}
      {conversionOffered && vatRates?.length === 0 && (
        <p role="alert">
          Für heute ist kein Umsatzsteuersatz hinterlegt. Die Vorschau ist nicht möglich; bitte
          einen Administrator bitten, die Umsatzsteuersätze zu pflegen.
        </p>
      )}
      {conversionOffered && vatRates !== undefined && vatRate !== undefined && (
        <VatConversionPreview
          mandateNumber={props.stored.mandateNumber}
          policyholderName={props.stored.policyholderName}
          rows={conversionRows}
          harvests={convertHarvests(positions, vatRate)}
          rates={vatRates}
          rate={vatRate}
          onRateChange={changeVatRate}
          applied={sumsBeforeConversion !== undefined}
          today={props.stored.today ?? new Date()}
          onApply={() => {
            applyConversion(vatRate);
          }}
          onUndo={undoConversion}
        />
      )}
      {!conversionOffered && sumsBeforeConversion !== undefined && (
        <p role="status">
          Die umgerechneten Beträge stehen noch im Formular.{' '}
          <button type="button" onClick={undoConversion}>
            Übernahme rückgängig machen
          </button>
        </p>
      )}
      {changing && (
        <fieldset className="sum-fields">
          <legend>Versicherungssummen in Euro</legend>
          {optierend && (
            // Follows the value in the form, so it shows as soon as „Ja“ is chosen (018 FR-004).
            <p className="notice">
              Optierend: Alle Beträge außer Häuslichem Inventar netto (ohne Umsatzsteuer) eingeben,
              auch die Positionen auf der Mandatsseite. Häusliches Inventar immer brutto.
            </p>
          )}
          <p className="hint">
            Die Summen 1 bis 4 ergeben sich aus Betrag × Anzahl ihrer Positionen und werden auf der
            Mandatsseite über die Positionen geändert.
            {conversionOffered && positions.length > 0 && (
              <>
                {' '}
                Bei der Übernahme der Umrechnung auf netto werden die Beträge der Positionen je
                Stück mit umgerechnet und auf volle 50 € aufgerundet (außer Häuslichem Inventar).
              </>
            )}
          </p>
          {SUM_FIELDS.map((field) => (
            <Fragment key={field}>
              {field === DEAD_STOCK_FIELDS[0] && (
                <p className="subtotal">
                  {DEAD_STOCK_GROUP}: Zwischensumme 2a bis 2c{' '}
                  {subtotalText(deadStockSubtotal((part) => typedAmount(values.sums[part])))}
                </p>
              )}
              {isPositionSum(field) ? (
                <Field
                  label={sumLabel(field)}
                  hint="aus Positionen berechnet"
                  error={errorOf(errors, `insuredSums.${field}`)}
                  saved={hints[`sums.${field}`]}
                >
                  {(id, describedBy) => (
                    // Shown, never typed: the sums 1 to 4 follow the positions (017 FR-005).
                    <output id={id} name={field} aria-describedby={describedBy}>
                      {values.sums[field]} €
                    </output>
                  )}
                </Field>
              ) : (
                <Field
                  label={sumLabel(field)}
                  required
                  error={errorOf(errors, `insuredSums.${field}`)}
                  saved={hints[`sums.${field}`]}
                  after={limitNote(field)}
                >
                  {(id, describedBy) => (
                    <input
                      id={id}
                      name={field}
                      autoComplete="off"
                      inputMode="decimal"
                      aria-required
                      aria-invalid={describedBy.includes('error')}
                      aria-describedby={describedBy}
                      readOnly={certificateLocked}
                      value={values.sums[field]}
                      onChange={(event) => {
                        if (field === 'clearanceAndSalvageCosts') {
                          setCappedAt(undefined);
                        }
                        setSuggestion(undefined);
                        setSum(field, event.target.value);
                      }}
                      onBlur={applyCap}
                    />
                  )}
                </Field>
              )}
              {field === 'precautionaryCover' && precautionBlock()}
            </Fragment>
          ))}
        </fieldset>
      )}
      {errors.length > 0 && (
        <p role="alert">Bitte die markierten Felder prüfen. Es wurde nichts gespeichert.</p>
      )}
      <div className="actions">
        <button type="submit" className="primary" disabled={sending}>
          {props.submitLabel}
        </button>
      </div>
    </form>
  );
}

/**
 * The saved choice of „Optierend“ as shown in the form.
 *
 * @param saved the raw saved value, if it differs
 * @returns the text, or undefined
 */
function vatHint(saved: string | undefined): string | undefined {
  if (saved === undefined) {
    return undefined;
  }
  return saved === 'true' ? 'Ja' : saved === 'false' ? 'Nein' : 'keine Angabe';
}

/** Properties of {@link Field}. */
export interface FieldProps {
  readonly label: string;
  readonly required?: boolean | undefined;
  readonly hint?: string | undefined;
  readonly error?: string | undefined;
  /** Shown below hint and error, for example the bank of an IBAN. */
  readonly after?: ReactNode;
  /** Value saved meanwhile, if it differs from a continued draft (025 FR-008). */
  readonly saved?: string | undefined;
  readonly children: (id: string, describedBy: string) => ReactNode;
}

/**
 * Label, control, hint and error of one field.
 *
 * @param props the properties
 * @returns the field
 */
export function Field(props: FieldProps): React.JSX.Element {
  const id = useId();
  const described = [
    props.hint === undefined ? undefined : `${id}-hint`,
    props.error === undefined ? undefined : `${id}-error`,
    props.saved === undefined ? undefined : `${id}-saved`,
  ]
    .filter((part) => part !== undefined)
    .join(' ');
  return (
    <div className="field">
      <label htmlFor={id}>
        {props.label}
        {props.required === true && ' *'}
      </label>
      {props.children(id, described)}
      {props.hint !== undefined && (
        <p id={`${id}-hint`} className="hint">
          {props.hint}
        </p>
      )}
      {props.error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {props.error}
        </p>
      )}
      {props.saved !== undefined && <DraftDifference id={`${id}-saved`} saved={props.saved} />}
      {props.after}
    </div>
  );
}

/**
 * Reads a typed amount for the subtotal of group 2.
 *
 * @param text the text of the field
 * @returns the amount in API format, null if empty, undefined if unreadable
 */
function typedAmount(text: string): string | null | undefined {
  if (text.trim() === '') {
    return null;
  }
  const result = parseAmount(text);
  return result.ok ? result.value : undefined;
}

/**
 * Text of the subtotal of group 2 in the form.
 *
 * @param subtotal the subtotal, or undefined if an amount is unreadable
 * @returns the text
 */
function subtotalText(subtotal: string | undefined): string {
  return subtotal === undefined ? '(noch nicht berechenbar)' : `${formatAmount(subtotal)} €`;
}

/**
 * Reads the typed sums for the check limits (013).
 *
 * @param sums the texts of the sum fields
 * @returns the sums in API format; empty or unreadable ones are undefined
 */
function readableSums(sums: Readonly<Record<SumField, string>>): ApiSums {
  const result: Partial<Record<SumField, string | undefined>> = {};
  for (const field of SUM_FIELDS) {
    result[field] = typedAmount(sums[field]) ?? undefined;
  }
  return result as ApiSums;
}

/**
 * Compares two amounts of the API exactly.
 *
 * @param amount the amount
 * @param limit the limit
 * @returns whether the amount is above the limit
 */
function isAbove(amount: string, limit: string): boolean {
  return apiCents(amount) > apiCents(limit);
}

/**
 * Reads an amount of the API in cents.
 *
 * @param amount the amount, for example `"1.5"`
 * @returns the cents
 */
function apiCents(amount: string): bigint {
  const [euros = '0', fraction = ''] = amount.split('.');
  return BigInt(euros) * 100n + BigInt(fraction.padEnd(2, '0'));
}
