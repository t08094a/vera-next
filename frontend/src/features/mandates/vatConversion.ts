/**
 * Conversion of the insured sums to amounts without VAT when a mandate becomes "optierend"
 * (008 FR-004 to FR-006, research R4, R5).
 *
 * A member entitled to deduct input tax gets no VAT replaced after a loss, so its sums count
 * without VAT. Each amount is divided by (1 + rate) in whole cents with `BigInt` and rounded
 * half up to the cent; floating point is never used (contracts/ui.md 001: Formulare).
 * Household contents are private and never converted. One rate applies to all other sums; the
 * user chooses it from the rates the administrators keep (008 FR-012), at most one decimal.
 */
import { parseAmount } from '../../shared/format/amount';
import type { components } from '../../shared/api/schema';
import { SUM_FIELDS, type SumField } from './mandateFormValues';

/** A VAT rate the administrators offer, from `GET /api/organisation/vat-rates` (008 FR-012). */
export type VatRate = components['schemas']['VatRate'];

/** A rate in percent as the API carries it: 0.1 to 99.9, at most one decimal. */
const RATE_FORMAT = /^(\d{1,2})(?:\.(\d))?$/;

/** Sums that are never converted: household contents are private (008 FR-006). */
const NEVER_CONVERTED: ReadonlySet<SumField> = new Set<SumField>(['householdContents']);

/** One row of the preview. Amounts in API format; `undefined` if the form value is unreadable. */
export interface ConvertedSum {
  readonly field: SumField;
  readonly before: string | undefined;
  /** Rate in percent as the API carries it, or `null` if the sum is not converted. */
  readonly rate: string | null;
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
 * @param rate the VAT rate in percent as the API carries it, for example `"19"` or `"5.5"`
 * @returns the amount without VAT in API format with two decimals, rounded half up to the cent
 * @throws {RangeError} if the amount or the rate is not in API format
 */
export function netAmount(gross: string, rate: string): string {
  // net cents = gross cents * 1000 / (1000 + rate in tenths of a percent), rounded half up by
  // adding half the divisor.
  const divisor = 1000n + toTenths(rate);
  const scaled = toCents(gross) * 1000n * 2n;
  return fromCents((scaled + divisor) / (divisor * 2n));
}

/**
 * Shows a rate in German format.
 *
 * @param rate the rate as the API carries it, for example `"5.5"`
 * @returns for example `"5,5 %"`
 */
export function formatRate(rate: string): string {
  return `${rate.replace('.', ',')} %`;
}

/**
 * Reads a rate in tenths of a percent.
 *
 * @param rate the rate, for example `"19"` or `"5.5"`
 * @returns for example `190n` or `55n`
 * @throws {RangeError} if the rate is not in API format
 */
function toTenths(rate: string): bigint {
  const match = RATE_FORMAT.exec(rate);
  if (match === null) {
    throw new RangeError('Not a rate of the API');
  }
  return BigInt(match[1] ?? '0') * 10n + BigInt(match[2] ?? '0');
}

/**
 * Converts the sums of the form.
 *
 * @param sums the sums as typed in the form (German format)
 * @param chosenRate the chosen VAT rate as the API carries it
 * @param computed sums computed from positions (010 FR-030); they stay as they are, because their
 *   positions carry the amounts
 * @returns one row per sum in contract order
 */
export function convertSums(
  sums: Readonly<Record<SumField, string>>,
  chosenRate: string,
  computed: ReadonlySet<SumField> = new Set<SumField>(),
): readonly ConvertedSum[] {
  return SUM_FIELDS.map((field) => {
    const parsed = parseAmount(sums[field]);
    const rate = NEVER_CONVERTED.has(field) || computed.has(field) ? null : chosenRate;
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
