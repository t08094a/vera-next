/**
 * Check limits of the single values 5 to 7 (013 FR-001 to FR-009; research R2, R6, R8).
 *
 * The base of all shares is the total insured sum, unrounded, including the precaution. All
 * amounts are whole cents in `BigInt` and the highest share is in tenths of a percent, so no
 * floating point is used and the limits apply strictly. The hints block nothing; only the cap of
 * the clearance costs is also checked by the server (FR-012).
 */
import { formatAmount } from '../../shared/format/amount';
import { SUM_FIELDS, type SumField } from './mandateFormValues';

/** The nine sums in API format; `undefined` for an unreadable value. */
export type ApiSums = Readonly<Record<SumField, string | undefined>>;

/** Hint texts by field. */
export type SumLimitHints = Partial<Record<SumField, string>>;

/** A suggestion for the precaution with the total it gives, in API format. */
export interface PrecautionarySuggestion {
  readonly precaution: string;
  readonly total: string;
}

/** Highest usual share of the precaution, in tenths of a percent (FR-002). */
const PRECAUTION_MAX_TENTHS = 200n;

/** Lowest usual share of the clearance costs, in tenths of a percent (FR-004). */
const CLEARANCE_MIN_TENTHS = 75n;

/** Lowest usual fire brigade costs in cents (FR-003). */
const FIRE_BRIGADE_MIN_CENTS = 500_000n;

/** Share of the precaution in the suggested total, in percent (FR-009). */
const SUGGESTED_PRECAUTION_PERCENT = 15n;

/** The suggested total is rounded up to multiples of 1,000 €, in cents (FR-009). */
const SUGGESTION_STEP_CENTS = 100_000n;

/** One hundred percent in tenths. */
const WHOLE_TENTHS = 1000n;

/** Cents per euro. */
const CENTS = 100n;

/** Amounts as the API carries them. */
const API_AMOUNT = /^(\d+)(?:\.(\d{1,2}))?$/;

/** A share as the API carries it: digits with at most one decimal. */
const PERCENT = /^(\d{1,2})(?:\.(\d))?$/;

/**
 * Computes the hints of the single values (FR-002 to FR-004, FR-006, FR-007). The clearance costs
 * above the highest amount get the hint of the detail page; the form caps them instead.
 *
 * @param sums the nine sums
 * @param maxPercent the highest share of the clearance costs, or `undefined` if not loaded
 * @param place where the hints appear: the form sets the highest amount when the field is left
 * @returns the hint texts by field; empty if all values are inside the limits
 */
export function sumLimitHints(
  sums: ApiSums,
  maxPercent: string | undefined,
  place: 'form' | 'detail' = 'detail',
): SumLimitHints {
  const hints: SumLimitHints = {};
  const fire = cents(sums.fireBrigadeCosts);
  if (fire !== undefined && fire < FIRE_BRIGADE_MIN_CENTS) {
    hints.fireBrigadeCosts = 'In der Regel mindestens 5.000 €.';
  }
  const all = allCents(sums);
  if (all === undefined) {
    return hints;
  }
  const base = total(all);
  if (base === 0n) {
    return hints;
  }
  const precaution = all.precautionaryCover;
  if (precaution * WHOLE_TENTHS > base * PRECAUTION_MAX_TENTHS) {
    hints.precautionaryCover = `Über 20 %: Die Vorsorge beträgt ${formatPercent(precaution, base)} % der Gesamtsumme.`;
  }
  const clearance = all.clearanceAndSalvageCosts;
  const tenths = maxPercent === undefined ? undefined : percentTenths(maxPercent);
  const cap = tenths === undefined ? undefined : capCents(base - clearance, tenths);
  if (cap !== undefined && tenths !== undefined && clearance > cap) {
    const when = place === 'form' ? 'beim Verlassen des Feldes' : 'beim nächsten Bearbeiten';
    hints.clearanceAndSalvageCosts = `Über dem Höchstbetrag von ${euros(cap)} € (${tenthsText(tenths)} %); ${when} wird er eingesetzt.`;
  } else if (clearance * WHOLE_TENTHS < base * CLEARANCE_MIN_TENTHS) {
    const range =
      tenths === undefined
        ? 'In der Regel mindestens 7,5 %'
        : `In der Regel zwischen 7,5 % und ${tenthsText(tenths)} % (Höchstanteil)`;
    hints.clearanceAndSalvageCosts = `${range}; aktuell ${formatPercent(clearance, base)} % der Gesamtsumme.`;
  }
  return hints;
}

/**
 * Computes the highest amount of the clearance costs: other sums × p ÷ (100 − p), rounded down
 * to the cent (FR-005).
 *
 * @param sums the nine sums
 * @param maxPercent the highest share as the API carries it, for example `"15"` or `"12.5"`
 * @returns the highest amount in API format, or `undefined` if a sum or the share is unreadable
 */
export function clearanceCap(sums: ApiSums, maxPercent: string): string | undefined {
  const all = allCents(sums);
  const tenths = percentTenths(maxPercent);
  if (all === undefined || tenths === undefined) {
    return undefined;
  }
  return fromCents(capCents(total(all) - all.clearanceAndSalvageCosts, tenths));
}

/**
 * Text of the hint after the form set the highest amount (FR-005, FR-006).
 *
 * @param cap the highest amount in API format
 * @param maxPercent the highest share as the API carries it
 * @returns the hint
 */
export function cappedHint(cap: string, maxPercent: string): string {
  const tenths = percentTenths(maxPercent) ?? 0n;
  return `Gedeckelt auf ${tenthsText(tenths)} % der Gesamtsumme: Höchstbetrag ${formatAmount(cap)} € eingesetzt.`;
}

/**
 * Suggests the precaution so that it is 15 % of a total rounded up to full 1,000 € (FR-009).
 *
 * @param sums the nine sums; the precaution itself is ignored
 * @returns the suggestion, or `undefined` if a sum is unreadable or the other sums are 0 €
 */
export function precautionarySuggestion(sums: ApiSums): PrecautionarySuggestion | undefined {
  const all = allCents({ ...sums, precautionaryCover: '0' });
  if (all === undefined) {
    return undefined;
  }
  const others = total(all);
  if (others === 0n) {
    return undefined;
  }
  const exactTotalDivisor = (CENTS - SUGGESTED_PRECAUTION_PERCENT) * SUGGESTION_STEP_CENTS;
  const steps = ceilDiv(others * CENTS, exactTotalDivisor);
  const sum = steps * SUGGESTION_STEP_CENTS;
  return { precaution: fromCents(sum - others), total: fromCents(sum) };
}

/**
 * Writes a share with one decimal, rounded half up, in German format.
 *
 * @param part the part
 * @param whole the whole, greater than 0
 * @returns for example `"23,8"`
 */
export function formatPercent(part: bigint, whole: bigint): string {
  const tenths = (part * WHOLE_TENTHS * 2n + whole) / (whole * 2n);
  return tenthsText(tenths);
}

/**
 * Highest amount in cents for other sums and a share in tenths, rounded down.
 *
 * @param others the other sums in cents
 * @param tenths the share in tenths of a percent
 * @returns the highest amount in cents
 */
function capCents(others: bigint, tenths: bigint): bigint {
  return (others * tenths) / (WHOLE_TENTHS - tenths);
}

/**
 * Reads all sums in cents.
 *
 * @param sums the sums
 * @returns the cents by field, or `undefined` if one is unreadable
 */
function allCents(sums: ApiSums): Record<SumField, bigint> | undefined {
  const result: Partial<Record<SumField, bigint>> = {};
  for (const field of SUM_FIELDS) {
    const value = cents(sums[field]);
    if (value === undefined) {
      return undefined;
    }
    result[field] = value;
  }
  return result as Record<SumField, bigint>;
}

/**
 * Adds all sums.
 *
 * @param all the cents by field
 * @returns the total in cents
 */
function total(all: Readonly<Record<SumField, bigint>>): bigint {
  return SUM_FIELDS.reduce((sum, field) => sum + all[field], 0n);
}

/**
 * Reads an amount in cents.
 *
 * @param amount amount in API format
 * @returns the cents, or `undefined` if missing or not in API format
 */
function cents(amount: string | undefined): bigint | undefined {
  const match = amount === undefined ? null : API_AMOUNT.exec(amount);
  if (match === null) {
    return undefined;
  }
  return BigInt(match[1] ?? '0') * CENTS + BigInt((match[2] ?? '').padEnd(2, '0'));
}

/**
 * Reads a share in tenths of a percent.
 *
 * @param percent the share as the API carries it
 * @returns the tenths, or `undefined` if not a share from 1 to 50
 */
function percentTenths(percent: string): bigint | undefined {
  const match = PERCENT.exec(percent);
  if (match === null) {
    return undefined;
  }
  const tenths = BigInt(match[1] ?? '0') * 10n + BigInt(match[2] ?? '0');
  return tenths >= 10n && tenths <= 500n ? tenths : undefined;
}

/**
 * Writes tenths of a percent with one decimal in German format.
 *
 * @param tenths the tenths
 * @returns for example `"15,0"`
 */
function tenthsText(tenths: bigint): string {
  return `${(tenths / 10n).toString()},${(tenths % 10n).toString()}`;
}

/**
 * Writes cents as euros in German format.
 *
 * @param value the cents
 * @returns for example `"150.000,00"`
 */
function euros(value: bigint): string {
  return formatAmount(fromCents(value));
}

/**
 * Writes cents in API format.
 *
 * @param value the cents
 * @returns for example `"1234.50"`
 */
function fromCents(value: bigint): string {
  return `${(value / CENTS).toString()}.${(value % CENTS).toString().padStart(2, '0')}`;
}

/**
 * Divides and rounds up, for positive numbers.
 *
 * @param dividend the dividend
 * @param divisor the divisor, greater than 0
 * @returns the quotient rounded up
 */
function ceilDiv(dividend: bigint, divisor: bigint): bigint {
  return (dividend + divisor - 1n) / divisor;
}
