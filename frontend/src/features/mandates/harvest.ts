/**
 * Harvest values (014 FR-002 to FR-011; research R1, R2, R5).
 *
 * The browser shows the amount while the user types; the server calculates it again and its
 * value counts. All numbers are whole hundredths in `BigInt`, the product is rounded once at the
 * end, half up to the cent, so no floating point is used (contracts/ui.md 001: Formulare).
 */
import { formatAmount } from '../../shared/format/amount';
import type { components } from '../../shared/api/schema';
import { netAmount } from './vatConversion';

/** Crop type codes of the API. */
export type CropType = components['schemas']['HarvestCropType'];

/** Unit of the yield of a Sonderkultur. */
export type HarvestYieldUnit = NonNullable<components['schemas']['HarvestInput']['yieldUnit']>;

/** Which inputs a crop type has (research R1). */
export type HarvestInputs = 'area' | 'quantity' | 'amount';

/** Properties of a crop type. */
export interface CropTypeInfo {
  readonly code: CropType;
  readonly label: string;
  readonly inputs: HarvestInputs;
  /** Unit of yield or quantity; `undefined` for Sonderkultur, whose unit is chosen. */
  readonly unit: string | undefined;
}

/** The crop types in the order of research R1. */
export const CROP_TYPES: readonly CropTypeInfo[] = [
  { code: 'GRAIN', label: 'Getreide', inputs: 'area', unit: 'dt' },
  { code: 'STRAW', label: 'Stroh', inputs: 'area', unit: 'dt' },
  { code: 'FORAGE', label: 'Futter', inputs: 'area', unit: 'dt' },
  { code: 'ROOT_CROPS', label: 'Hackfrüchte', inputs: 'area', unit: 'dt' },
  { code: 'SPECIAL_CROP', label: 'Sonderkultur', inputs: 'area', unit: undefined },
  { code: 'PURCHASED_FEED', label: 'Futterzukauf', inputs: 'quantity', unit: 'dt' },
  { code: 'SILAGE_MAIZE', label: 'Silomais', inputs: 'quantity', unit: 'm³' },
  {
    code: 'OLD_HARVEST_STOCKS',
    label: 'Vorräte aus alter Ernte',
    inputs: 'amount',
    unit: undefined,
  },
  { code: 'CLEARANCE_WORK', label: 'Aufräumarbeiten', inputs: 'amount', unit: undefined },
];

/** Units of a Sonderkultur with their short names. */
export const YIELD_UNITS: readonly { readonly code: HarvestYieldUnit; readonly label: string }[] = [
  { code: 'QUINTAL', label: 'dt' },
  { code: 'KILOGRAM', label: 'kg' },
  { code: 'TONNE', label: 't' },
  { code: 'LITRE', label: 'l' },
  { code: 'PIECE', label: 'Stück' },
];

/**
 * The properties of a crop type.
 *
 * @param code the crop type
 * @returns its properties
 */
export function cropType(code: CropType): CropTypeInfo {
  const info = CROP_TYPES.find((crop) => crop.code === code);
  if (info === undefined) {
    throw new RangeError('Unknown crop type');
  }
  return info;
}

/**
 * The short name of a yield unit.
 *
 * @param code the unit
 * @returns for example `"kg"`
 */
export function yieldUnitLabel(code: HarvestYieldUnit): string {
  return YIELD_UNITS.find((unit) => unit.code === code)?.label ?? code;
}

/** Numbers of a harvest value as the API carries them: at most two decimals, not negative. */
const DECIMAL = /^(\d+)(?:\.(\d{1,2}))?$/;

/** Hundredths per unit. */
const HUNDRED = 100n;

/** Amounts of optierende mandates are rounded up to multiples of 50 €, in cents (FR-010). */
const FIFTY_EUROS = 5000n;

/** Highest amount the API accepts, in cents. */
const MAX_CENTS = 99_999_999_999n;

/**
 * The value of a calculated harvest value: the product of its factors, rounded half up to the
 * cent at the end (FR-005, research R2).
 *
 * @param factors area, yield per ha and price, or quantity and price, in API format
 * @returns the value in API format with two decimals
 * @throws {RangeError} if a factor is not in API format
 */
export function harvestValue(factors: readonly string[]): string {
  let product = 1n;
  for (const factor of factors) {
    product *= toHundredths(factor);
  }
  // The product has 2 × n decimals; cents keep two of them.
  const divisor = HUNDRED ** BigInt(Math.max(factors.length - 1, 0));
  return fromCents((product * 2n + divisor) / (divisor * 2n));
}

/**
 * The amount of a calculated harvest value: for an optierendes mandate rounded up to full 50 €
 * (FR-010).
 *
 * @param factors the factors in API format
 * @param vatDeductible whether the mandate is optierend
 * @returns the amount in API format, or `undefined` if it is above the highest amount
 * @throws {RangeError} if a factor is not in API format
 */
export function harvestAmount(
  factors: readonly string[],
  vatDeductible: boolean,
): string | undefined {
  let cents = toHundredths(harvestValue(factors));
  if (vatDeductible) {
    cents = ((cents + FIFTY_EUROS - 1n) / FIFTY_EUROS) * FIFTY_EUROS;
  }
  return cents > MAX_CENTS ? undefined : fromCents(cents);
}

/**
 * The price without VAT, half up to the cent (FR-010, 008 research R4).
 *
 * @param gross the price with VAT in API format
 * @param rate the VAT rate in percent as the API carries it
 * @returns the price without VAT in API format
 */
export function netPrice(gross: string, rate: string): string {
  return netAmount(gross, rate);
}

/**
 * The hint text of FR-011 for an optierendes mandate.
 *
 * @param unrounded the value before rounding to 50 €, in API format
 * @returns the text
 */
export function vatHint(unrounded: string): string {
  return `Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet (ungerundet ${formatAmount(unrounded)} €)`;
}

/** The inputs of a harvest value as the API returns them. */
export interface HarvestFigures {
  readonly cropType: CropType;
  readonly area?: string | null;
  readonly yieldPerHectare?: string | null;
  readonly yieldUnit?: HarvestYieldUnit | null;
  readonly quantity?: string | null;
  readonly price?: string | null;
}

/**
 * The calculation as text for the list, for example `"70 ha × 80 dt/ha × 20,00 €/dt"`.
 *
 * @param figures the inputs
 * @returns the text, or `undefined` for crop types with an entered amount
 */
export function calculationText(figures: HarvestFigures): string | undefined {
  const info = cropType(figures.cropType);
  const chosen = figures.yieldUnit ?? undefined;
  const unit = info.unit ?? (chosen === undefined ? '' : yieldUnitLabel(chosen));
  const price = figures.price ?? undefined;
  if (price === undefined) {
    return undefined;
  }
  const priceText = `${formatAmount(price)} €/${unit}`;
  const area = figures.area ?? undefined;
  const yieldPerHectare = figures.yieldPerHectare ?? undefined;
  const quantity = figures.quantity ?? undefined;
  if (info.inputs === 'area' && area !== undefined && yieldPerHectare !== undefined) {
    return `${number(area)} ha × ${number(yieldPerHectare)} ${unit}/ha × ${priceText}`;
  }
  if (info.inputs === 'quantity' && quantity !== undefined) {
    return `${number(quantity)} ${unit} × ${priceText}`;
  }
  return undefined;
}

/** A share as the API carries it: digits with at most one decimal. */
const PERCENT = /^(\d{1,3})(?:\.(\d))?$/;

/**
 * The hint on the share of the clearance work in sum 1 (FR-007, research R5). The bounds are
 * inside; with sum 1 = 0 € there is no hint.
 *
 * @param harvestSum sum 1 in API format
 * @param clearance the clearance work in sum 1 in API format
 * @param minPercent the lower bound in percent as the API carries it
 * @param maxPercent the upper bound in percent as the API carries it
 * @returns the hint, or `undefined` if the share is inside the range
 */
export function clearanceShareHint(
  harvestSum: string,
  clearance: string,
  minPercent: string,
  maxPercent: string,
): string | undefined {
  const sum = toHundredths(harvestSum);
  if (sum === 0n) {
    return undefined;
  }
  const work = toHundredths(clearance);
  // share in tenths of a percent = work × 1000 ÷ sum; compared by cross multiplication
  const scaled = work * 1000n;
  const below = scaled < sum * tenths(minPercent);
  const above = scaled > sum * tenths(maxPercent);
  if (!below && !above) {
    return undefined;
  }
  const shareTenths = (scaled * 2n + sum) / (sum * 2n);
  return (
    `Aufräumarbeiten in der Regel zwischen ${percent(minPercent)} und ${percent(maxPercent)}; ` +
    `aktuell ${formatTenths(shareTenths)} % der Erntewerte.`
  );
}

/**
 * A percentage in German format.
 *
 * @param value as the API carries it, for example `"7.5"`
 * @returns for example `"7,5 %"`
 */
function percent(value: string): string {
  return `${value.replace('.', ',')} %`;
}

/**
 * Tenths of a percent with one decimal.
 *
 * @param value tenths
 * @returns for example `"5,0"`
 */
function formatTenths(value: bigint): string {
  return `${(value / 10n).toString()},${(value % 10n).toString()}`;
}

/**
 * Parses a share in tenths of a percent.
 *
 * @param value as the API carries it
 * @returns tenths
 * @throws {RangeError} if not in API format
 */
function tenths(value: string): bigint {
  const match = PERCENT.exec(value);
  if (match === null) {
    throw new RangeError('Not a share of the API');
  }
  return BigInt(match[1] ?? '0') * 10n + BigInt(match[2] ?? '0');
}

/**
 * A number of a harvest value in German format without trailing zeros.
 *
 * @param value in API format
 * @returns for example `"12,5"`
 */
function number(value: string): string {
  const cents = toHundredths(value);
  const integer = groupThousands((cents / HUNDRED).toString());
  const decimals = trimZeros((cents % HUNDRED).toString().padStart(2, '0'));
  return decimals === '' ? integer : `${integer},${decimals}`;
}

/**
 * Separates thousands with dots, without a regular expression.
 *
 * @param digits the digits of a whole number
 * @returns for example `"1.234"`
 */
function groupThousands(digits: string): string {
  const groups: string[] = [];
  for (let end = digits.length; end > 0; end -= 3) {
    groups.unshift(digits.slice(Math.max(0, end - 3), end));
  }
  return groups.join('.');
}

/**
 * Removes trailing zeros of decimals.
 *
 * @param decimals for example `"50"`
 * @returns for example `"5"`
 */
function trimZeros(decimals: string): string {
  let end = decimals.length;
  while (end > 0 && decimals[end - 1] === '0') {
    end -= 1;
  }
  return decimals.slice(0, end);
}

/**
 * Parses a number in hundredths.
 *
 * @param value in API format
 * @returns hundredths
 * @throws {RangeError} if not in API format
 */
function toHundredths(value: string): bigint {
  const match = DECIMAL.exec(value);
  if (match === null) {
    throw new RangeError('Not a number of the API');
  }
  return BigInt(match[1] ?? '0') * HUNDRED + BigInt((match[2] ?? '').padEnd(2, '0'));
}

/**
 * Formats cents in API format.
 *
 * @param cents the cents
 * @returns for example `"15065.00"`
 */
function fromCents(cents: bigint): string {
  return `${(cents / HUNDRED).toString()}.${(cents % HUNDRED).toString().padStart(2, '0')}`;
}

/** What the hint on the clearance work needs from a mandate. */
export interface HarvestMandate {
  readonly content: { readonly insuredSums: { readonly harvestValue: string } };
  readonly positions?: readonly {
    readonly insuredSum: string;
    readonly value: string;
    readonly harvest?: { readonly cropType: CropType } | null;
  }[];
}

/** What the hint needs from the check limits. */
export interface HarvestClearanceRange {
  readonly harvestClearanceMinPercent: string;
  readonly harvestClearanceMaxPercent: string;
}

/**
 * The hint at sum 1 on the share of the clearance work (014 FR-007, contracts/ui.md). Only a sum
 * 1 made of harvest value positions shows it: a sum entered by hand does not tell the clearance
 * work.
 *
 * @param mandate the mandate with its positions
 * @param range the range of the administrators, or `undefined` while not loaded
 * @returns the hint, or `undefined`
 */
export function clearanceWorkHint(
  mandate: HarvestMandate,
  range: Partial<HarvestClearanceRange> | undefined,
): string | undefined {
  const low = range?.harvestClearanceMinPercent;
  const high = range?.harvestClearanceMaxPercent;
  if (low === undefined || high === undefined) {
    return undefined;
  }
  const harvests = (mandate.positions ?? []).filter(
    (position) =>
      position.insuredSum === 'harvestValue' &&
      position.harvest !== null &&
      position.harvest !== undefined,
  );
  if (harvests.length === 0) {
    return undefined;
  }
  let cents = 0n;
  for (const position of harvests) {
    if (position.harvest?.cropType === 'CLEARANCE_WORK') {
      cents += toHundredths(position.value);
    }
  }
  return clearanceShareHint(mandate.content.insuredSums.harvestValue, fromCents(cents), low, high);
}
