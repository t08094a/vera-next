/**
 * Texts of the reference values (014 FR-014, FR-020; contracts/ui.md). The values are only shown
 * as orientation and never put into a field.
 */
import type { CropType } from './harvest';
import type { ReferencePriceIssue, ReferenceValues, ReferenceYield } from './referenceApi';

/** Source of the yields with licence (FR-014). */
export const YIELD_SOURCE =
  'Quelle: Statistisches Bundesamt (Destatis), GENESIS-Online 41241-0001, Datenlizenz by-2-0';

/** Source of the prices with the data basis. */
export const PRICE_SOURCE =
  'Quelle: LfL Bayern; Datenbasis: BBV-Marktberichtstelle, AMI, LfL-IBA, LfL-IQE';

/** Rows of the price telegram in the order of the table. */
export const PRICE_ROWS: readonly {
  readonly code: keyof ReferencePriceIssue['prices'];
  readonly label: string;
}[] = [
  { code: 'WHEAT_BREAD', label: 'B-Weizen' },
  { code: 'MALTING_BARLEY', label: 'Braugerste' },
  { code: 'FEED_BARLEY', label: 'Futtergerste' },
  { code: 'GRAIN_MAIZE', label: 'Körnermais' },
  { code: 'RAPESEED', label: 'Raps' },
  { code: 'SOYBEANS', label: 'Sojabohnen' },
];

/** Reference crops per crop type of the form. */
const YIELD_CULTURES: Partial<Record<CropType, readonly ReferenceYield['culture'][]>> = {
  GRAIN: ['GRAIN'],
  FORAGE: ['FORAGE'],
  ROOT_CROPS: ['POTATOES', 'SUGAR_BEET'],
  SILAGE_MAIZE: ['SILAGE_MAIZE'],
};

/** Names of the reference crops where several are shown. */
const CULTURE_LABELS: Readonly<Record<ReferenceYield['culture'], string>> = {
  GRAIN: 'Getreide',
  POTATOES: 'Kartoffeln',
  SUGAR_BEET: 'Zuckerrüben',
  SILAGE_MAIZE: 'Silomais',
  FORAGE: 'Futter',
};

/** Price rows per crop type of the form. */
const PRICE_CROPS: Partial<Record<CropType, readonly (keyof ReferencePriceIssue['prices'])[]>> = {
  GRAIN: PRICE_ROWS.map((row) => row.code),
  PURCHASED_FEED: ['FEED_BARLEY'],
};

/**
 * A decimal of the API in German format.
 *
 * @param value for example `69.9`
 * @param digits decimals shown
 * @returns for example `69,9`
 */
export function germanDecimal(value: string, digits: number): string {
  return new Intl.NumberFormat('de-DE', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  }).format(Number(value));
}

/**
 * The month of an issue as on the telegram.
 *
 * @param issueMonth for example `2026-11`
 * @returns for example `11/2026`
 */
export function issueLabel(issueMonth: string): string {
  const [year, month] = issueMonth.split('-');
  return `${month ?? ''}/${year ?? ''}`;
}

/**
 * The hint on the yield of a crop type.
 *
 * @param crop the crop type
 * @param values the reference values, or undefined
 * @returns the text, or undefined without values
 */
export function yieldHint(
  crop: CropType | undefined,
  values: ReferenceValues | undefined,
): string | undefined {
  const cultures = crop === undefined ? undefined : YIELD_CULTURES[crop];
  if (cultures === undefined || values === undefined) {
    return undefined;
  }
  const found = cultures
    .map((culture) => values.yields.find((item) => item.culture === culture))
    .filter((item): item is ReferenceYield => item !== undefined);
  if (found.length === 0) {
    return undefined;
  }
  const mass = crop === 'SILAGE_MAIZE' ? ' Grünmasse' : '';
  const [only] = found;
  if (found.length === 1 && only !== undefined) {
    return (
      `Durchschnitt Deutschland ${String(only.harvestYear)}: ` +
      `${germanDecimal(only.yieldPerHectare, 1)} dt/ha${mass}. ${YIELD_SOURCE}`
    );
  }
  const parts = found.map(
    (item) =>
      `${CULTURE_LABELS[item.culture]} ${germanDecimal(item.yieldPerHectare, 1)} dt/ha ` +
      `(${String(item.harvestYear)})`,
  );
  return `Durchschnitt Deutschland: ${parts.join(', ')}. ${YIELD_SOURCE}`;
}

/**
 * The hint on the price of a crop type: net prices of the newest telegram.
 *
 * @param crop the crop type
 * @param values the reference values, or undefined
 * @returns the text, or undefined without values
 */
export function priceHint(
  crop: CropType | undefined,
  values: ReferenceValues | undefined,
): string | undefined {
  const rows = crop === undefined ? undefined : PRICE_CROPS[crop];
  const issue = values?.prices ?? undefined;
  if (rows === undefined || issue === undefined) {
    return undefined;
  }
  const parts = PRICE_ROWS.filter((row) => rows.includes(row.code)).flatMap((row) => {
    const price = issue.prices[row.code];
    return price === undefined ? [] : [`${row.label} ${germanDecimal(price, 2)} €/dt`];
  });
  if (parts.length === 0) {
    return undefined;
  }
  return (
    `LfL-Preistelegramm ${issueLabel(issue.issueMonth)} (KW ${String(issue.calendarWeek)}), ` +
    `netto (ohne Umsatzsteuer): ${parts.join(', ')}. ${PRICE_SOURCE}`
  );
}
