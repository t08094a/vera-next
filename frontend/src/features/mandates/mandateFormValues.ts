/**
 * Values of the mandate form and their conversion to the API (contracts/ui.md: Formulare).
 *
 * The form holds every field as text, amounts in German format. Before sending, amounts become
 * decimal strings without floating point, the IBAN loses its grouping spaces, empty optional
 * fields become `null`. Everything else is checked by the server (Constitution II).
 */
import type { components } from '../../shared/api/schema';
import type { FieldError } from '../../shared/api/client';
import { formatAmount, parseAmount } from '../../shared/format/amount';
import { formatIban, normalizeIban } from '../../shared/format/iban';

/** Content of a mandate as the API carries it. */
export type MandateInput = components['schemas']['MandateInput'];

/** Content of a new mandate, which has no insured sums yet (033 FR-001). */
export type NewMandateInput = Omit<components['schemas']['NewMandateInput'], 'insuredSums'>;

/** The person, address and direct debit authorisation of a new policyholder (042 FR-003). */
export interface HolderInput extends Pick<
  NewMandateInput,
  'policyholder' | 'address' | 'directDebit'
> {
  readonly bankAccount: NonNullable<NewMandateInput['bankAccount']> | null;
}

/** A mandate as the API returns it. */
export type Mandate = components['schemas']['Mandate'];

/** Names of the nine insured sums in contract order. */
export const SUM_FIELDS = [
  'harvestValue',
  'deadStock',
  'deadStockCommercial',
  'deadStockSingleItems',
  'livestock',
  'householdContents',
  'precautionaryCover',
  'fireBrigadeCosts',
  'clearanceAndSalvageCosts',
] as const;

/** Name of one insured sum. */
export type SumField = (typeof SUM_FIELDS)[number];

/** Labels of the insured sums (data-model.md: Begriffe; 012 FR-003), without numbers. */
export const SUM_LABELS: Readonly<Record<SumField, string>> = {
  harvestValue: 'Erntewerte',
  deadStock: 'Totes Inventar',
  deadStockCommercial: 'Totes Inventar Gewerbebetrieb',
  deadStockSingleItems: 'Totes Inventar Einzelstücke',
  livestock: 'Lebendes Inventar',
  householdContents: 'Häusliches Inventar',
  precautionaryCover: 'Vorsorgeversicherung',
  fireBrigadeCosts: 'Feuerwehrkosten',
  clearanceAndSalvageCosts: 'Aufräumungs- und Rettungskosten',
};

/** Choice of "Optierend". */
export type VatChoice = '' | 'true' | 'false';

/** All fields of the form as typed. */
export interface MandateFormValues {
  readonly company: string;
  readonly firstName: string;
  readonly lastName: string;
  readonly phone: string;
  readonly mobile: string;
  readonly email: string;
  readonly street: string;
  readonly houseNumber: string;
  readonly postalCode: string;
  readonly city: string;
  readonly directDebit: boolean;
  readonly accountHolder: string;
  readonly iban: string;
  readonly validFrom: string;
  readonly memberSince: string;
  readonly publicNote: string;
  readonly internalNote: string;
  readonly vatDeductible: VatChoice;
  /** Versicherungsbetrieb ist gewerblich (019 FR-003); Nein if not stated. */
  readonly commercialOperation: boolean;
  readonly sums: Readonly<Record<SumField, string>>;
}

/**
 * Values of an empty creation form; direct debit is preset to "Ja" (contracts/ui.md). The creation
 * form neither shows nor sends the sums; they are 0,00 € and follow in the draft (033 FR-001).
 */
export const EMPTY_VALUES: MandateFormValues = {
  company: '',
  firstName: '',
  lastName: '',
  phone: '',
  mobile: '',
  email: '',
  street: '',
  houseNumber: '',
  postalCode: '',
  city: '',
  directDebit: true,
  accountHolder: '',
  iban: '',
  validFrom: '',
  memberSince: '',
  publicNote: '',
  internalNote: '',
  vatDeductible: '',
  commercialOperation: false,
  sums: {
    harvestValue: '0,00',
    deadStock: '0,00',
    deadStockCommercial: '0,00',
    deadStockSingleItems: '0,00',
    livestock: '0,00',
    householdContents: '0,00',
    precautionaryCover: '0,00',
    fireBrigadeCosts: '0,00',
    clearanceAndSalvageCosts: '0,00',
  },
};

/** Result of the conversion: the input, or the fields the browser already refuses. */
export type Conversion =
  | { readonly ok: true; readonly input: MandateInput }
  | { readonly ok: false; readonly errors: readonly FieldError[] };

/**
 * Turns an empty text into `null`.
 *
 * @param text the text
 * @returns the text, or `null` if it is empty after trimming
 */
function optional(text: string): string | null {
  return text.trim() === '' ? null : text;
}

/**
 * Converts the form into the API input.
 *
 * @param values the form values
 * @returns the input, or the amount fields that cannot be read
 */
export function toInput(values: MandateFormValues): Conversion {
  const errors: FieldError[] = [];
  const sums: Partial<Record<SumField, string>> = {};
  for (const field of SUM_FIELDS) {
    const result = parseAmount(values.sums[field]);
    if (result.ok) {
      sums[field] = result.value;
    } else {
      errors.push({ field: `insuredSums.${field}`, code: `AMOUNT_${result.error}` });
    }
  }
  if (errors.length > 0) {
    return { ok: false, errors };
  }
  return {
    ok: true,
    input: { ...toNewInput(values), insuredSums: sums as Record<SumField, string> },
  };
}

/**
 * Converts the creation form into the API input, without insured sums: a draft of an earlier
 * version of the form may still hold some (033 FR-001).
 *
 * @param values the form values
 * @returns the input
 */
export function toNewInput(values: MandateFormValues): NewMandateInput {
  return {
    ...toHolderInput(values),
    validFrom: values.validFrom,
    memberSince: optional(values.memberSince),
    publicNote: optional(values.publicNote),
    internalNote: optional(values.internalNote),
    vatDeductible: values.vatDeductible === '' ? null : values.vatDeductible === 'true',
    commercialOperation: values.commercialOperation,
  };
}

/**
 * Converts only what belongs to the policyholder (042 FR-003).
 *
 * @param values the form values
 * @returns person, address and direct debit authorisation
 */
export function toHolderInput(values: MandateFormValues): HolderInput {
  const phone = optional(values.phone);
  const mobile = optional(values.mobile);
  const email = optional(values.email);
  return {
    policyholder: {
      company: optional(values.company),
      firstName: optional(values.firstName),
      lastName: optional(values.lastName),
      contact:
        phone === null && mobile === null && email === null ? null : { phone, mobile, email },
    },
    address: {
      street: values.street,
      houseNumber: values.houseNumber,
      postalCode: values.postalCode,
      city: values.city,
    },
    directDebit: values.directDebit,
    bankAccount: values.directDebit
      ? { accountHolder: values.accountHolder, iban: normalizeIban(values.iban) }
      : null,
  };
}

/**
 * Fills the form from a stored mandate.
 *
 * @param content the content of the mandate
 * @returns the form values
 */
export function fromInput(content: MandateInput): MandateFormValues {
  const contact = content.policyholder.contact;
  const bank = content.bankAccount;
  const sums = {} as Record<SumField, string>;
  for (const field of SUM_FIELDS) {
    sums[field] = formatAmount(content.insuredSums[field]);
  }
  return {
    company: content.policyholder.company ?? '',
    firstName: content.policyholder.firstName ?? '',
    lastName: content.policyholder.lastName ?? '',
    phone: contact?.phone ?? '',
    mobile: contact?.mobile ?? '',
    email: contact?.email ?? '',
    street: content.address.street,
    houseNumber: content.address.houseNumber,
    postalCode: content.address.postalCode,
    city: content.address.city,
    directDebit: content.directDebit,
    accountHolder: bank?.accountHolder ?? '',
    iban: bank === null || bank === undefined ? '' : formatIban(bank.iban),
    validFrom: content.validFrom,
    memberSince: content.memberSince ?? '',
    publicNote: content.publicNote ?? '',
    internalNote: content.internalNote ?? '',
    vatDeductible:
      content.vatDeductible === null || content.vatDeductible === undefined
        ? ''
        : content.vatDeductible
          ? 'true'
          : 'false',
    commercialOperation: content.commercialOperation === true,
    sums,
  };
}
