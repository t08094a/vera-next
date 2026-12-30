/**
 * Raw values of the mandate forms as flat draft values and back (025 research R3). The field lists
 * match the allowlist of the server (`backend/src/main/resources/mandate/draft-fields.json`); a test
 * compares both, and the compiler compares them with the values of the forms.
 */
import type { MandateFormValues } from '../mandates/mandateFormValues';
import type { PositionFormValues } from '../mandates/PositionForm';
import type { PositionGroupFormValues } from '../mandates/PositionGroupForm';
import type { DraftForm, DraftValues } from './draftsApi';

/** Fields of the mandate forms; the sums as `sums.<sum>`. */
const MANDATE_FIELDS = [
  'company',
  'firstName',
  'lastName',
  'phone',
  'mobile',
  'email',
  'street',
  'houseNumber',
  'postalCode',
  'city',
  'directDebit',
  'accountHolder',
  'iban',
  'validFrom',
  'memberSince',
  'publicNote',
  'internalNote',
  'vatDeductible',
  'commercialOperation',
  'sums.harvestValue',
  'sums.deadStock',
  'sums.deadStockCommercial',
  'sums.deadStockSingleItems',
  'sums.livestock',
  'sums.householdContents',
  'sums.precautionaryCover',
  'sums.fireBrigadeCosts',
  'sums.clearanceAndSalvageCosts',
] as const;

/** Fields of the position form. */
const POSITION_FIELDS = [
  'kind',
  'insuredSum',
  'groupId',
  'templateId',
  'proposeTemplate',
  'title',
  'amount',
  'quantity',
  'sortOrder',
  'description',
  'internalNote',
  'publicNote',
  'registrationPlate',
  'manufacturer',
  'model',
  'vehicleType',
  'firstRegistration',
  'vin',
  'machineManufacturer',
  'machineModel',
  'serialNumber',
  'yearOfManufacture',
  'variant',
  'machineType',
  'measureValue',
  'measureUnit',
  'cropType',
  'area',
  'yieldPerHectare',
  'yieldUnit',
  'harvestQuantity',
  'price',
  'itemOutside',
  'itemCommunity',
  'itemFirst',
  'itemAcquired',
  'itemPrice',
  'itemModel',
  'itemYear',
  'itemPlate',
  'itemSerial',
] as const satisfies readonly (keyof PositionFormValues)[];

/** Fields of the group form. */
const GROUP_FIELDS = [
  'insuredSum',
  'kind',
  'name',
  'sortOrder',
  'buildingId',
] as const satisfies readonly (keyof PositionGroupFormValues)[];

/** Fields of the building form. */
const BUILDING_FIELDS = ['name'] as const;

/** Allowed fields per form, as on the server. */
export const DRAFT_FIELDS: Readonly<Record<DraftForm, readonly string[]>> = {
  MANDATE_CREATE: MANDATE_FIELDS,
  MANDATE_EDIT: MANDATE_FIELDS,
  BUILDING: BUILDING_FIELDS,
  POSITION: POSITION_FIELDS,
  POSITION_GROUP: GROUP_FIELDS,
};

/** Fails to compile if a field of the form values is missing in a list. */
type Missing<T, L extends readonly string[]> = Exclude<keyof T, L[number]>;

/** The position form has no field outside the list. */
const POSITION_COMPLETE: Missing<PositionFormValues, typeof POSITION_FIELDS> extends never
  ? true
  : never = true;

/** The group form has no field outside the list. */
const GROUP_COMPLETE: Missing<PositionGroupFormValues, typeof GROUP_FIELDS> extends never
  ? true
  : never = true;

/** The mandate form has no field outside the list (the sums are one nested field). */
const MANDATE_COMPLETE: Exclude<
  keyof MandateFormValues,
  (typeof MANDATE_FIELDS)[number] | 'sums'
> extends never
  ? true
  : never = true;

/** All three checks, so the compiler evaluates them. */
export const DRAFT_FIELDS_COMPLETE: readonly [true, true, true] = [
  POSITION_COMPLETE,
  GROUP_COMPLETE,
  MANDATE_COMPLETE,
];

/**
 * Turns the values of a form into flat draft values; nested objects (the sums) as `key.sub`.
 *
 * @param values the values of the form
 * @returns the draft values
 */
export function toDraftValues(values: object): DraftValues {
  const result: Record<string, string | boolean> = {};
  for (const [key, value] of Object.entries(values)) {
    if (typeof value === 'string' || typeof value === 'boolean') {
      result[key] = value;
    } else if (value !== null && typeof value === 'object') {
      for (const [sub, nested] of Object.entries(value as Record<string, unknown>)) {
        if (typeof nested === 'string' || typeof nested === 'boolean') {
          result[`${key}.${sub}`] = nested;
        }
      }
    }
  }
  return result;
}

/**
 * Puts draft values onto the values a form starts with; only known fields of the same type are
 * taken, so a draft can never inject anything else.
 *
 * @param base the values the form starts with
 * @param draft the values of the draft
 * @returns the values of the form with the draft
 */
export function fromDraftValues<T extends object>(base: T, draft: DraftValues): T {
  const result: Record<string, unknown> = { ...(base as Record<string, unknown>) };
  for (const [key, value] of Object.entries(draft)) {
    const dot = key.indexOf('.');
    if (dot < 0) {
      if (typeof result[key] === typeof value) {
        result[key] = value;
      }
      continue;
    }
    const outer = key.slice(0, dot);
    const inner = key.slice(dot + 1);
    const nested = result[outer];
    if (nested !== null && typeof nested === 'object') {
      const copy = { ...(nested as Record<string, unknown>) };
      if (typeof copy[inner] === typeof value) {
        copy[inner] = value;
        result[outer] = copy;
      }
    }
  }
  return result as T;
}

/**
 * The fields whose draft value differs from the saved one (FR-008).
 *
 * @param saved the values of the saved state
 * @param draft the values of the draft
 * @returns the differing field names
 */
export function draftDifferences(saved: DraftValues, draft: DraftValues): ReadonlySet<string> {
  const keys = new Set([...Object.keys(saved), ...Object.keys(draft)]);
  return new Set([...keys].filter((key) => saved[key] !== draft[key]));
}

/**
 * The saved value of a field as text for the hint.
 *
 * @param saved the values of the saved state
 * @param key the field
 * @returns the text; a switch as „Ja“ or „Nein“
 */
export function savedText(saved: DraftValues, key: string): string {
  const value = saved[key];
  if (typeof value === 'boolean') {
    return value ? 'Ja' : 'Nein';
  }
  return value ?? '';
}
