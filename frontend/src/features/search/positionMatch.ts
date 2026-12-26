/**
 * Compares a position with a term as `PositionMatcher` on the server (026 FR-002, FR-003, FR-009; 029
 * FR-002, research R2): every word must occur in the position or in the names around it, at least one
 * in the position itself. A new searched field belongs into both and into `search-cases.json`.
 */
import { CROP_TYPES } from '../mandates/harvest';
import { MACHINE_TYPES, VEHICLE_TYPES, type Position } from '../mandates/positionsApi';
import { compact, normalize, type Word } from './searchText';

/** Most places named for a position. */
const MAX_PLACES = 3;

/** Longest text of a place. */
const MAX_TEXT = 160;

/** Characters shown before the found word in an excerpt. */
const LEAD = 60;

/** The field whose text is never repeated as a place (026 FR-009). */
const INTERNAL_NOTE = 'internalNote';

/** A place where a word was found. */
export interface Place {
  /** The name of the field, as in the hits of the search. */
  readonly field: string;
  /** The value or an excerpt; null for the internal remark. */
  readonly text: string | null;
}

/** A name around a position that only narrows the result. */
export interface Surrounding {
  /** What it names, for example „Gebäude“. */
  readonly label: string;
  /** The name. */
  readonly name: string;
}

/** A searched field. */
interface Field {
  /** Its name. */
  readonly name: string;
  /** The value as entered. */
  readonly value: string;
  /** The normalized value. */
  readonly normalized: string;
  /** The value without separators, only for identifiers. */
  readonly compact?: string;
}

/** A position prepared for the comparison, so typing does not normalize its texts again. */
export interface Searchable {
  /** The searched fields that have a value, identifiers first. */
  readonly fields: readonly Field[];
  /** The names around it. */
  readonly surroundings: readonly (Surrounding & { readonly normalized: string })[];
}

/** Why a position matches. */
export interface Match {
  /** Where words were found that the title lacks. */
  readonly places: readonly Place[];
  /** The names that contributed a word the position lacks. */
  readonly surroundings: readonly Surrounding[];
}

/**
 * The searched fields of a position in the order of the server.
 *
 * @param position the position
 * @returns name, value and whether separators are disregarded
 */
function rawFields(
  position: Position,
): readonly (readonly [string, string | null | undefined, 'identifier'?])[] {
  const { vehicle, machine, singleItem, harvest } = position;
  return [
    ['title', position.title],
    ['vehicle.registrationPlate', vehicle?.registrationPlate, 'identifier'],
    ['vehicle.vin', vehicle?.vin, 'identifier'],
    ['vehicle.manufacturer', vehicle?.manufacturer],
    ['vehicle.model', vehicle?.model],
    [
      'vehicle.vehicleType',
      VEHICLE_TYPES.find((type) => type.value === vehicle?.vehicleType)?.label,
    ],
    ['machine.serialNumber', machine?.serialNumber, 'identifier'],
    ['machine.manufacturer', machine?.manufacturer],
    ['machine.model', machine?.model],
    ['machine.variant', machine?.variant],
    ['machine.yearOfManufacture', machine?.yearOfManufacture],
    [
      'machine.machineType',
      MACHINE_TYPES.find((type) => type.value === machine?.machineType)?.label,
    ],
    ['singleItem.registrationPlate', singleItem?.registrationPlate, 'identifier'],
    ['singleItem.serialNumber', singleItem?.serialNumber, 'identifier'],
    ['singleItem.model', singleItem?.model],
    ['singleItem.yearOfManufacture', singleItem?.yearOfManufacture],
    ['harvest.cropType', CROP_TYPES.find((type) => type.code === harvest?.cropType)?.label],
    ['description', position.description],
    ['publicNote', position.publicNote],
    [INTERNAL_NOTE, position.internalNote],
  ];
}

/**
 * Prepares a position.
 *
 * @param position the position
 * @param surroundings the names of its group and building
 * @returns the prepared position
 */
export function searchable(position: Position, surroundings: readonly Surrounding[]): Searchable {
  const fields: Field[] = [];
  for (const [name, value, identifier] of rawFields(position)) {
    if (value !== null && value !== undefined) {
      const normalized = normalize(value);
      fields.push({
        name,
        value,
        normalized,
        ...(identifier === undefined ? {} : { compact: compact(normalized) }),
      });
    }
  }
  return {
    fields,
    surroundings: surroundings.map((entry) => ({ ...entry, normalized: normalize(entry.name) })),
  };
}

/**
 * Whether a normalized value contains a word.
 *
 * @param word the word
 * @param normalized the normalized value
 * @param compacted the value without separators, for identifiers
 * @returns true if it does
 */
function contains(word: Word, normalized: string, compacted?: string): boolean {
  return normalized.includes(word.text) || compacted?.includes(word.compact) === true;
}

/**
 * Whether a UTF-16 unit is the second half of a character.
 *
 * @param text the text
 * @param index the index
 * @returns true for a low surrogate
 */
function isLowSurrogate(text: string, index: number): boolean {
  const unit = text.charCodeAt(index);
  return unit >= 0xdc00 && unit <= 0xdfff;
}

/**
 * A text, or its part around the first occurrence of a word.
 *
 * @param text the text
 * @param word the word
 * @returns at most {@link MAX_TEXT} characters
 */
function excerpt(text: string, word: Word): string {
  if (text.length <= MAX_TEXT) {
    return text;
  }
  let found = 0;
  for (const token of text.matchAll(/[^ \t\n\v\f\r]+/g)) {
    const normalized = normalize(token[0]);
    if (contains(word, normalized, compact(normalized))) {
      found = token.index;
      break;
    }
  }
  // Two characters are left for the ellipses at both ends.
  const length = MAX_TEXT - 2;
  let start = Math.min(Math.max(0, found - LEAD), text.length - length);
  let end = start + length;
  if (isLowSurrogate(text, start)) {
    start++;
  }
  if (end < text.length && isLowSurrogate(text, end)) {
    end--;
  }
  return `${start > 0 ? '…' : ''}${text.slice(start, end)}${end < text.length ? '…' : ''}`;
}

/**
 * The places of the words that the title lacks.
 *
 * @param words the words
 * @param fields the searched fields
 * @returns at most {@link MAX_PLACES} places
 */
function placesOf(words: readonly Word[], fields: readonly Field[]): readonly Place[] {
  const title = fields.find((field) => field.name === 'title');
  const missing = words.filter((word) => title?.normalized.includes(word.text) !== true);
  const places: Place[] = [];
  for (const field of fields) {
    const word = missing.find((entry) => contains(entry, field.normalized, field.compact));
    if (word !== undefined && field !== title && places.length < MAX_PLACES) {
      places.push({
        field: field.name,
        text: field.name === INTERNAL_NOTE ? null : excerpt(field.value, word),
      });
    }
  }
  return places;
}

/**
 * Compares a position with the words of a term.
 *
 * @param words the words
 * @param subject the prepared position
 * @returns why it matches, or undefined if it does not
 */
export function matchPosition(words: readonly Word[], subject: Searchable): Match | undefined {
  const { fields, surroundings } = subject;
  const elsewhere = words.filter(
    (word) => !fields.some((field) => contains(word, field.normalized, field.compact)),
  );
  if (
    elsewhere.length === words.length ||
    !elsewhere.every((word) => surroundings.some((entry) => contains(word, entry.normalized)))
  ) {
    return undefined;
  }
  return {
    places: placesOf(words, fields),
    surroundings: surroundings
      .filter((entry) => elsewhere.some((word) => contains(word, entry.normalized)))
      .map(({ label, name }) => ({ label, name })),
  };
}
