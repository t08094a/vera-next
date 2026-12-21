/**
 * Fixed grouping of the nine insured sums (spec 012 FR-001 to FR-003, FR-005).
 *
 * The sums keep their API field names; numbers, group 2 and the single values exist only in the
 * interface (FR-007). The contract order of {@link SUM_FIELDS} is already the order 1 to 7.
 */
import { SUM_LABELS, type SumField } from './mandateFormValues';
import { sumOf } from './vatConversion';

/** Number of each sum in the grouping. */
export const SUM_NUMBERS: Readonly<Record<SumField, string>> = {
  harvestValue: '1',
  deadStock: '2a',
  deadStockCommercial: '2b',
  deadStockSingleItems: '2c',
  livestock: '3',
  householdContents: '4',
  precautionaryCover: '5',
  fireBrigadeCosts: '6',
  clearanceAndSalvageCosts: '7',
};

/** The three sums of group 2 (Totes Inventar), in order. */
export const DEAD_STOCK_FIELDS: readonly SumField[] = [
  'deadStock',
  'deadStockCommercial',
  'deadStockSingleItems',
];

/** Heading of group 2. */
export const DEAD_STOCK_GROUP = '2. Totes Inventar';

/**
 * Sums 1 to 4, which always follow from their positions and are never typed (spec 017 FR-001,
 * FR-005): amount times quantity, 0,00 € without positions.
 */
export const POSITION_SUM_FIELDS: readonly SumField[] = [
  'harvestValue',
  'deadStock',
  'deadStockCommercial',
  'deadStockSingleItems',
  'livestock',
  'householdContents',
];

/**
 * Whether a sum follows from its positions.
 *
 * @param field the field name of the sum
 * @returns true for the sums 1 to 4
 */
export function isPositionSum(field: string): boolean {
  return POSITION_SUM_FIELDS.some((sum) => sum === field);
}

/** How the amounts of a sum count: without VAT (`netto`) or with VAT (`brutto`) (spec 018). */
export type ValueBasis = 'netto' | 'brutto';

/**
 * How the amounts of a sum count for a mandate (spec 018 FR-001): for an optierendes mandate all
 * sums are without VAT except the household contents, which are always with VAT. For any other
 * mandate nothing is marked, because everything counts with VAT as before.
 *
 * @param vatDeductible the value of „optierend“ of the mandate
 * @param field the field name of the sum
 * @returns `netto` or `brutto` for an optierendes mandate, otherwise `undefined`
 */
export function valueBasis(
  vatDeductible: boolean | null | undefined,
  field: string,
): ValueBasis | undefined {
  if (vatDeductible !== true) {
    return undefined;
  }
  return field === 'householdContents' ? 'brutto' : 'netto';
}

/** Sums that are single values: one amount typed by hand, no positions (FR-005). */
export const SINGLE_VALUE_FIELDS: readonly SumField[] = [
  'precautionaryCover',
  'fireBrigadeCosts',
  'clearanceAndSalvageCosts',
];

/**
 * Whether a sum is a single value.
 *
 * @param field the field name of the sum
 * @returns true for Vorsorge, Feuerwehrkosten and Aufräumungs- und Rettungskosten
 */
export function isSingleValue(field: string): boolean {
  return SINGLE_VALUE_FIELDS.some((single) => single === field);
}

/**
 * Whether a sum belongs to group 2.
 *
 * @param field the field name of the sum
 * @returns true for 2a to 2c
 */
export function isDeadStock(field: string): boolean {
  return DEAD_STOCK_FIELDS.some((part) => part === field);
}

/**
 * Label of a sum with its number, for example "1. Erntewerte", "2b) Totes Inventar
 * Gewerbebetrieb" or "6. Feuerwehrkosten (Einzelwert)".
 *
 * @param field the field name of the sum
 * @returns the label
 */
export function sumLabel(field: SumField): string {
  const number = SUM_NUMBERS[field];
  const prefix = isDeadStock(field) ? `${number})` : `${number}.`;
  const suffix = isSingleValue(field) ? ' (Einzelwert)' : '';
  return `${prefix} ${SUM_LABELS[field]}${suffix}`;
}

/**
 * Subtotal of group 2 (FR-002); missing values count as 0. Only shown, never stored.
 *
 * @param amountOf the amount of a sum in API format, null if it is empty, undefined if unreadable
 * @returns the subtotal in API format, or undefined if an amount is unreadable
 */
export function deadStockSubtotal(
  amountOf: (field: SumField) => string | null | undefined,
): string | undefined {
  return sumOf(
    DEAD_STOCK_FIELDS.map((field) => {
      const amount = amountOf(field);
      return amount === null ? '0' : amount;
    }),
  );
}
