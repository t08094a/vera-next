/**
 * The filter finds the same positions and places as the search (029 FR-002, SC-003, research R2): the
 * cases are the ones that `SearchCasesTest` applies to the server.
 */
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import type { Position } from '../mandates/positionsApi';
import { matchPosition, searchable, type Place } from './positionMatch';
import { words } from './searchText';

/** A shared case (data-model.md: Prüffälle). */
interface SearchCase {
  /** What it shows. */
  readonly name: string;
  /** The position. */
  readonly position: Partial<Position>;
  /** Names around the position. */
  readonly surroundings: readonly string[];
  /** The term. */
  readonly term: string;
  /** The places, null for no hit. */
  readonly expected: readonly Place[] | null;
}

/** The cases, shared with the server. */
const CASES = JSON.parse(
  readFileSync(
    resolve(process.cwd(), '../backend/src/test/resources/mandate/search-cases.json'),
    'utf8',
  ),
) as readonly SearchCase[];

/**
 * A complete position of the API.
 *
 * @param extra the fields of the case
 * @returns the position
 */
function position(extra: Partial<Position>): Position {
  return {
    id: 'P'.repeat(22),
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title: 'Position',
    amount: '4711.00',
    quantity: '1',
    value: '4711.00',
    hasPhoto: false,
    ...extra,
  };
}

/** A stove in the kitchen of the house. */
const STOVE = searchable(position({ title: 'Herd', description: 'Gas' }), [
  { label: 'Raum oder Gruppe', name: 'Küche' },
  { label: 'Gebäude', name: 'Wohnhaus' },
]);

describe('gemeinsame Prüffälle von Suche und Filter', () => {
  it.each(CASES.map((entry) => [entry.name, entry] as const))('%s', (_name, entry) => {
    const subject = searchable(
      position(entry.position),
      entry.surroundings.map((name) => ({ label: 'Umfeld', name })),
    );
    expect(matchPosition(words(entry.term), subject)?.places ?? null).toEqual(entry.expected);
  });
});

describe('Namen im Umfeld', () => {
  it('nennt nur Namen, die ein in der Position fehlendes Wort beitrugen', () => {
    expect(matchPosition(words('küche herd'), STOVE)?.surroundings).toEqual([
      { label: 'Raum oder Gruppe', name: 'Küche' },
    ]);
    expect(matchPosition(words('herd wohnhaus küche'), STOVE)?.surroundings).toHaveLength(2);
    expect(matchPosition(words('herd gas'), STOVE)?.surroundings).toEqual([]);
  });

  it('findet ohne Wörter nichts', () => {
    expect(matchPosition([], STOVE)).toBeUndefined();
  });
});
