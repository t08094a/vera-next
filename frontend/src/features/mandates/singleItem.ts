/**
 * Rules of single items above the value limit in the dead stock for the position form (spec 019
 * FR-001 to FR-007, FR-018; contracts/ui.md). The server checks everything again.
 */
import { DEAD_STOCK_FIELDS } from './sumGroups';
import type { SumField } from './mandateFormValues';
import type { PositionKind } from './positionsApi';
import type { SingleItemRules } from './singleItemRulesApi';

/** Sum 2c, where single items are written off (019 FR-006). */
export const SINGLE_ITEMS: SumField = 'deadStockSingleItems';

/**
 * Converts an amount in API format to cents, so that comparisons have no rounding error.
 *
 * @param amount for example `"50000.01"`
 * @returns the cents
 */
function cents(amount: string): bigint {
  const [whole = '0', fraction = ''] = amount.split('.');
  return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2));
}

/**
 * Whether a position is a single item above the value limit: in the dead stock (2a to 2c), not a
 * harvest value, amount per piece above the value limit of today (019 FR-001, FR-002).
 *
 * @param rules the rules of today, or undefined while not loaded
 * @param insuredSum the chosen sum
 * @param kind the chosen kind
 * @param amount the amount per piece in API format, or undefined if not valid
 * @returns whether the form asks for the single item details
 */
export function isSingleItem(
  rules: SingleItemRules | undefined,
  insuredSum: SumField,
  kind: PositionKind,
  amount: string | undefined,
): boolean {
  if (rules === undefined || amount === undefined || kind === 'HARVEST') {
    return false;
  }
  return (
    DEAD_STOCK_FIELDS.some((field) => field === insuredSum) &&
    cents(amount) > cents(rules.valueLimit)
  );
}

/** What {@link versionStart} needs of a mandate. */
export interface VersionedMandate {
  /** The content with „gültig ab“ of the mandate. */
  readonly content: { readonly validFrom: string };
  /** The open version, if any. */
  readonly openVersion?: { readonly number: number };
}

/**
 * The day a new single item starts to be insured, for the default of its first depreciation (020
 * research R11): in version 1 „gültig ab“ of the mandate; in a later open version its valid-from
 * date is not yet fixed and lies today at the earliest, so today.
 *
 * @param mandate the mandate with its open version
 * @param today today
 * @returns the ISO date
 */
export function versionStart(mandate: VersionedMandate, today: Date = new Date()): string {
  if (mandate.openVersion === undefined || mandate.openVersion.number <= 1) {
    return mandate.content.validFrom;
  }
  const month = String(today.getMonth() + 1).padStart(2, '0');
  const day = String(today.getDate()).padStart(2, '0');
  return `${String(today.getFullYear())}-${month}-${day}`;
}

/**
 * The default of the first depreciation: the 1st of January after „gültig ab“ of the mandate;
 * in the year of the start nothing is written off (019 FR-007).
 *
 * @param validFrom „gültig ab“, ISO date
 * @returns the ISO date of the 1st of January of the next year
 */
export function defaultFirstDepreciation(validFrom: string): string {
  return `${String(Number(validFrom.slice(0, 4)) + 1)}-01-01`;
}

/**
 * Whether a single item outside 2c meets a condition and so belongs to 2c (019 FR-018).
 *
 * @param insuredSum the chosen sum
 * @param mostlyUsedOutside used mostly outside the farm
 * @param contractingCommunity belongs to a contracting co-ownership
 * @param commercial whether the farm is commercial
 * @returns whether the hint appears
 */
export function belongsToSingleItems(
  insuredSum: SumField,
  mostlyUsedOutside: boolean,
  contractingCommunity: boolean,
  commercial: boolean,
): boolean {
  return (
    insuredSum !== SINGLE_ITEMS &&
    DEAD_STOCK_FIELDS.some((field) => field === insuredSum) &&
    (mostlyUsedOutside || contractingCommunity || commercial)
  );
}

/**
 * A percentage of the rules in German.
 *
 * @param percent for example `"7.5"`
 * @returns for example `"7,5"`
 */
export function germanPercent(percent: string): string {
  return percent.replace('.', ',');
}
