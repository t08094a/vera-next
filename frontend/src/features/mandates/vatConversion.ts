/**
 * Conversion of the insured sums to amounts without VAT when a mandate becomes "optierend"
 * (008 FR-004 to FR-006, research R4, R5).
 *
 * A member entitled to deduct input tax gets no VAT replaced after a loss, so its sums count
 * without VAT. Each amount is divided by (1 + rate) in whole cents with `BigInt` and rounded
 * half up to the cent; floating point is never used (contracts/ui.md 001: Formulare).
 * Household contents are private and never converted. One rate applies to all other sums; the
 * user chooses it from the rates of the current law.
 */
import { parseAmount } from '../../shared/format/amount';
import { SUM_FIELDS, type SumField } from './mandateFormValues';

/** A VAT rate the user can choose, with the note shown to explain it. */
export interface VatRateChoice {
  /** Rate in percent. */
  readonly rate: number;
  /** Name and legal basis. */
  readonly label: string;
  /** When the rate applies. */
  readonly note: string;
}

/**
 * The VAT rates of the current law, the first is the default (decision of the product owner
 * 2026-12-10: rate after current law, today 19 %, user informed about the possible rates and
 * chooses; research R4). A change of the law is a change of this list.
 */
export const VAT_RATE_CHOICES: readonly VatRateChoice[] = [
  {
    rate: 19,
    label: '19 % – allgemeiner Steuersatz (§ 12 Abs. 1 UStG)',
    note: 'Regelfall: Gebäudeteile, Maschinen, Geräte, Vorräte, Leistungen wie Aufräumung.',
  },
  {
    rate: 7,
    label: '7 % – ermäßigter Steuersatz (§ 12 Abs. 2 Nr. 1 UStG, Anlage 2)',
    note:
      'Nur für bestimmte Gegenstände, z. B. Getreide, Kartoffeln, Gemüse, Futterpflanzen, ' +
      'Stroh, Hausrinder, Hausschweine, Hausschafe, Hausziegen, Hausgeflügel; nicht für Pferde.',
  },
];

/** The rate preselected in the preview. */
export const DEFAULT_VAT_RATE = 19;

/** Sums that are never converted: household contents are private (008 FR-006). */
const NEVER_CONVERTED: ReadonlySet<SumField> = new Set<SumField>(['householdContents']);

/** One row of the preview. Amounts in API format; `undefined` if the form value is unreadable. */
export interface ConvertedSum {
  readonly field: SumField;
  readonly before: string | undefined;
  /** Rate in percent, or `null` if the sum is not converted. */
  readonly rate: number | null;
  readonly after: string | undefined;
}

/** Amounts as the API carries them, at most two decimals, never negative. */
const API_AMOUNT = /^(\d+)(?:\.(\d{1,2}))?$/;

/** Cents per euro, as big integer. */
const CENTS = 100n;

/**
 * Takes the VAT out of an amount.
 *
 * @param gross amount with VAT in API format, for example `"119000.00"`
 * @param ratePercent the VAT rate in percent
 * @returns the amount without VAT in API format with two decimals, rounded half up to the cent
 * @throws {RangeError} if the amount is not in API format
 */
export function netAmount(gross: string, ratePercent: number): string {
  // net cents = gross cents * 100 / (100 + rate), rounded half up by adding half the divisor.
  const divisor = BigInt(100 + ratePercent);
  const scaled = toCents(gross) * CENTS * 2n;
  return fromCents((scaled + divisor) / (divisor * 2n));
}

/**
 * Converts the sums of the form.
 *
 * @param sums the sums as typed in the form (German format)
 * @param ratePercent the chosen VAT rate in percent
 * @returns one row per sum in contract order
 */
export function convertSums(
  sums: Readonly<Record<SumField, string>>,
  ratePercent: number,
): readonly ConvertedSum[] {
  return SUM_FIELDS.map((field) => {
    const parsed = parseAmount(sums[field]);
    const rate = NEVER_CONVERTED.has(field) ? null : ratePercent;
    if (!parsed.ok) {
      return { field, before: undefined, rate, after: undefined };
    }
    return {
      field,
      before: parsed.value,
      rate,
      after: rate === null ? parsed.value : netAmount(parsed.value, rate),
    };
  });
}

/**
 * Adds amounts exactly.
 *
 * @param amounts amounts in API format; `undefined` stands for an unreadable amount
 * @returns the total in API format, or `undefined` if one amount is missing
 */
export function sumOf(amounts: readonly (string | undefined)[]): string | undefined {
  let total = 0n;
  for (const amount of amounts) {
    if (amount === undefined) {
      return undefined;
    }
    total += toCents(amount);
  }
  return fromCents(total);
}

/**
 * Reads an amount of the API in whole cents.
 *
 * @param amount the amount, for example `"1.5"`
 * @returns the amount in cents
 * @throws {RangeError} if the amount is not in API format
 */
function toCents(amount: string): bigint {
  const match = API_AMOUNT.exec(amount);
  if (match === null) {
    throw new RangeError('Not an amount of the API');
  }
  const euros = BigInt(match[1] ?? '0');
  const fraction = BigInt((match[2] ?? '').padEnd(2, '0'));
  return euros * CENTS + fraction;
}

/**
 * Writes whole cents in API format.
 *
 * @param cents the cents
 * @returns for example `"1234.50"`
 */
function fromCents(cents: bigint): string {
  const euros = cents / CENTS;
  const rest = cents % CENTS;
  return `${euros.toString()}.${rest.toString().padStart(2, '0')}`;
}
