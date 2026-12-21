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
import { cropType, harvestAmount, harvestValue, type HarvestFigures } from './harvest';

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

/** Positions are rounded up to multiples of 50 €, in cents (Jochen 2026-12-16). */
const POSITION_STEP = 5000n;

/**
 * Takes the VAT out of the amount of a position per piece and rounds up to full 50 € (010 FR-030).
 *
 * @param gross amount per piece with VAT in API format
 * @param rate the VAT rate in percent as the API carries it
 * @returns the amount without VAT, a multiple of 50 €, in API format
 * @throws {RangeError} if the amount or the rate is not in API format
 */
export function positionNetAmount(gross: string, rate: string): string {
  // steps = ceil(gross cents * 1000 / ((1000 + rate in tenths) * 5000))
  const divisor = (1000n + toTenths(rate)) * POSITION_STEP;
  const scaled = toCents(gross) * 1000n;
  return fromCents(((scaled + divisor - 1n) / divisor) * POSITION_STEP);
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

/** A position as far as the conversion needs it (010 FR-030). */
export interface PositionAmount {
  readonly insuredSum: string;
  /** Amount per piece in API format. */
  readonly amount: string;
  /** Whole number. */
  readonly quantity: string;
  /** Title, shown in the rows of the harvest values. */
  readonly title?: string;
  /** Inputs of a harvest value (014), if it is one. */
  readonly harvest?: HarvestFigures | null;
}

/** A converted harvest value of the preview (014 FR-010, FR-011). */
export interface ConvertedHarvest {
  readonly title: string;
  readonly priceBefore: string;
  readonly priceAfter: string;
  /** Value with the net price before rounding up to 50 €. */
  readonly unrounded: string;
  /** Amount after rounding up to 50 €, or `undefined` if too large. */
  readonly amount: string | undefined;
}

/**
 * The factors of a calculated harvest value with another price.
 *
 * @param harvest the inputs
 * @param price the price in API format
 * @returns the factors, or `undefined` for crop types with an entered amount
 */
function harvestFactors(harvest: HarvestFigures, price: string): string[] | undefined {
  const inputs = cropType(harvest.cropType).inputs;
  const area = harvest.area ?? undefined;
  const yieldPerHectare = harvest.yieldPerHectare ?? undefined;
  const quantity = harvest.quantity ?? undefined;
  if (inputs === 'area' && area !== undefined && yieldPerHectare !== undefined) {
    return [area, yieldPerHectare, price];
  }
  if (inputs === 'quantity' && quantity !== undefined) {
    return [quantity, price];
  }
  return undefined;
}

/**
 * Converts the calculated harvest values: price without VAT to the cent, amount calculated again
 * and rounded up to full 50 € (014 FR-010), exactly as the server does.
 *
 * @param positions the stored positions
 * @param rate the VAT rate as the API carries it
 * @returns one row per calculated harvest value
 */
export function convertHarvests(
  positions: readonly PositionAmount[],
  rate: string,
): readonly ConvertedHarvest[] {
  const rows: ConvertedHarvest[] = [];
  for (const position of positions) {
    const harvest = position.harvest ?? undefined;
    const price = harvest?.price ?? undefined;
    if (harvest === undefined || price === undefined) {
      continue;
    }
    const priceAfter = netAmount(price, rate);
    const factors = harvestFactors(harvest, priceAfter);
    if (factors !== undefined) {
      rows.push({
        title: position.title ?? '',
        priceBefore: price,
        priceAfter,
        unrounded: harvestValue(factors),
        amount: harvestAmount(factors, true),
      });
    }
  }
  return rows;
}

/**
 * The amount of a position after the conversion (010 FR-030, 014 FR-010).
 *
 * @param position the position
 * @param rate the VAT rate as the API carries it
 * @returns the amount times quantity in API format, or `undefined` if too large
 */
function convertedPosition(position: PositionAmount, rate: string): string | undefined {
  const harvest = position.harvest ?? undefined;
  const price = harvest?.price ?? undefined;
  if (harvest !== undefined && price !== undefined) {
    const factors = harvestFactors(harvest, netAmount(price, rate));
    if (factors !== undefined) {
      return harvestAmount(factors, true);
    }
  }
  return timesQuantity(positionNetAmount(position.amount, rate), position.quantity);
}

/**
 * Converts the sums of the form.
 *
 * A sum with positions (010 FR-030) is the total of its positions, each converted per piece,
 * rounded up to full 50 € and multiplied by its quantity, exactly as the server converts them when
 * the change is saved. The sums 1 to 4 always follow their positions (017 FR-001): without
 * positions they are 0.00 and stay 0.00, so only the single values 5 to 7 are converted with the
 * rate itself.
 *
 * @param sums the sums as typed in the form (German format)
 * @param chosenRate the chosen VAT rate as the API carries it
 * @param positions the stored positions; sums that have some are computed from them
 * @returns one row per sum in contract order
 */
export function convertSums(
  sums: Readonly<Record<SumField, string>>,
  chosenRate: string,
  positions: readonly PositionAmount[] = [],
): readonly ConvertedSum[] {
  return SUM_FIELDS.map((field) => {
    const parsed = parseAmount(sums[field]);
    const rate = NEVER_CONVERTED.has(field) ? null : chosenRate;
    const own = positions.filter((position) => position.insuredSum === field);
    if (!parsed.ok) {
      return { field, before: undefined, rate, after: undefined };
    }
    if (own.length > 0 && rate !== null) {
      return {
        field,
        before: parsed.value,
        rate,
        after: sumOf(own.map((position) => convertedPosition(position, rate))),
      };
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
 * Multiplies an amount by a quantity exactly.
 *
 * @param amount amount in API format
 * @param quantity whole number
 * @returns the product in API format
 * @throws {RangeError} if the amount is not in API format or the quantity no whole number
 */
export function timesQuantity(amount: string, quantity: string): string {
  if (!/^\d+$/.test(quantity)) {
    throw new RangeError('Not a quantity');
  }
  return fromCents(toCents(amount) * BigInt(quantity));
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
