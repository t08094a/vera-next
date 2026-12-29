/**
 * The 14 fields of the product information sheet in the order of Implementing Regulation (EU)
 * 2017/1469 (043 FR-001 to FR-005, FR-010, FR-012; contracts/ui.md). The labels of the sections are
 * the prescribed headings. The server checks everything again.
 */
import type { components } from '../../shared/api/schema';

/** The texts of a sheet. */
export type ProductSheet = components['schemas']['ProductSheet'];

/** Name of a field. */
export type SheetKey = keyof ProductSheet;

/** A field of the form. */
export interface SheetField {
  /** Its name in the contract. */
  readonly key: SheetKey;
  /** Its label. */
  readonly label: string;
  /** What belongs there. */
  readonly hint: string;
  /** Most characters. */
  readonly maxLength: number;
  /** Height of the field; 1 for a single line. */
  readonly rows: number;
}

/** Most characters of a section. */
const SECTION_LENGTH = 5_000;

/** What sections with a coloured sign need. */
const ITEM = 'Mindestens ein Punkt mit „- “.';

/**
 * A section of the sheet.
 *
 * @param key its name in the contract
 * @param label the prescribed heading
 * @param hint what belongs there
 * @returns the field
 */
function section(key: SheetKey, label: string, hint: string): SheetField {
  return { key, label, hint, maxLength: SECTION_LENGTH, rows: 6 };
}

/** The fields of the head. */
export const HEAD_FIELDS: readonly SheetField[] = [
  {
    key: 'company',
    label: 'Unternehmen (Name, Sitz und Mitgliedstaat)',
    hint: 'Eine Zeile.',
    maxLength: 200,
    rows: 1,
  },
  {
    key: 'status',
    label: 'Aufsichtsrechtlicher Status',
    hint: 'Eine Zeile, zum Beispiel „kleinerer Versicherungsverein auf Gegenseitigkeit“.',
    maxLength: 200,
    rows: 1,
  },
  {
    key: 'authority',
    label: 'Aufsichtsbehörde',
    hint: 'Eine Zeile: Name und Anschrift der Behörde, die den Verein beaufsichtigt.',
    maxLength: 200,
    rows: 1,
  },
  {
    key: 'product',
    label: 'Produkt',
    hint: 'Eine Zeile: Name der Versicherung.',
    maxLength: 150,
    rows: 1,
  },
  {
    key: 'notice',
    label: 'Hinweis auf die vollständigen Informationen',
    hint: 'Steht im Kasten über den Abschnitten. Höchstens 10 Zeilen.',
    maxLength: 500,
    rows: 4,
  },
];

/** The nine sections. */
export const SECTION_FIELDS: readonly SheetField[] = [
  section(
    'type',
    'Um welche Art von Versicherung handelt es sich?',
    'Ein oder zwei Sätze zur Versicherung.',
  ),
  section(
    'insured',
    'Was ist versichert?',
    `Versicherte Gefahren, Sachen und Summen. ${ITEM} Zusatzleistungen mit „+ “.`,
  ),
  section('notInsured', 'Was ist nicht versichert?', `Was außen vor bleibt. ${ITEM}`),
  section(
    'restrictions',
    'Gibt es Deckungsbeschränkungen?',
    `Ausschlüsse, Selbstbehalte und Grenzen. ${ITEM}`,
  ),
  section('area', 'Wo bin ich versichert?', `Der Ort, an dem der Schutz gilt. ${ITEM}`),
  section(
    'obligations',
    'Welche Verpflichtungen habe ich?',
    'Pflichten zu Beginn, während der Laufzeit und im Schadenfall.',
  ),
  section('payment', 'Wann und wie zahle ich?', 'Fälligkeit und Zahlungsweg.'),
  section('term', 'Wann beginnt und endet die Deckung?', 'Beginn, Dauer und Ende.'),
  section('cancellation', 'Wie kann ich den Vertrag kündigen?', 'Fristen und Form.'),
];

/** All fields in their order. */
export const SHEET_FIELDS: readonly SheetField[] = [...HEAD_FIELDS, ...SECTION_FIELDS];

/** A sheet without any text. */
export const EMPTY_SHEET: ProductSheet = {
  company: '',
  status: '',
  authority: '',
  product: '',
  notice: '',
  type: '',
  insured: '',
  notInsured: '',
  restrictions: '',
  area: '',
  obligations: '',
  payment: '',
  term: '',
  cancellation: '',
};
