/**
 * Tests of the request and the messages of the search (026 FR-005, FR-016; tasks.md T015).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { REQUEST_FAILED_EVENT, REQUEST_SUCCEEDED_EVENT } from '../../shared/api/client';
import { stubServer } from '../../test/session';
import { MANDATE_ID } from '../../test/mandates';
import { queryProblem, searchPositions, searchProblem, type SearchInput } from './searchApi';

/** The search request. */
const CALL = 'POST /api/mandates/position-search';

/** A search over all mandates. */
const INPUT: SearchInput = {
  query: 'nea ab123',
  area: { kind: 'all' },
  includeArchived: true,
  includeEarlierVersions: false,
};

/**
 * The message of a refused search.
 *
 * @param status the status
 * @param body the problem
 * @returns the message
 */
async function problemOf(status: number, body: object): Promise<string> {
  stubServer({ [CALL]: { status, body: { status, ...body } } });
  return searchPositions(INPUT).then(
    () => 'kein Fehler',
    (error: unknown) => searchProblem(error),
  );
}

describe('searchApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sendet Begriff und Auswahl nur im Rumpf', async () => {
    const requests = stubServer({
      [CALL]: { status: 200, body: { total: 0, complete: true, hits: [] } },
    });

    await searchPositions(INPUT);
    await searchPositions({
      ...INPUT,
      area: {
        kind: 'mandate',
        mandateId: MANDATE_ID,
        versionNumber: 2,
        draft: false,
        hasEarlierVersions: true,
      },
      includeEarlierVersions: true,
    });

    expect(requests).toEqual([
      {
        call: CALL,
        body: {
          query: 'nea ab123',
          mandateId: null,
          versionNumber: null,
          includeArchived: true,
          includeEarlierVersions: false,
        },
      },
      {
        call: CALL,
        body: {
          query: 'nea ab123',
          mandateId: MANDATE_ID,
          versionNumber: 2,
          includeArchived: false,
          includeEarlierVersions: true,
        },
      },
    ]);
  });

  it('zählt für ein offenes Einstellungsformular nicht als gespeicherte Änderung (025)', async () => {
    const heard = vi.fn();
    window.addEventListener(REQUEST_SUCCEEDED_EVENT, heard);
    window.addEventListener(REQUEST_FAILED_EVENT, heard);

    stubServer({ [CALL]: { status: 200, body: { total: 0, complete: true, hits: [] } } });
    await searchPositions(INPUT);
    await problemOf(429, { code: 'USAGE_LIMIT_EXCEEDED' });

    window.removeEventListener(REQUEST_SUCCEEDED_EVENT, heard);
    window.removeEventListener(REQUEST_FAILED_EVENT, heard);
    expect(heard).not.toHaveBeenCalled();
  });

  it('prüft Länge und Zeichen wie der Server', () => {
    expect(queryProblem('ab')).toBeUndefined();
    expect(queryProblem('a'.repeat(100))).toBeUndefined();
    expect(queryProblem('Ä1')).toBeUndefined();
    expect(queryProblem('')).toBe('Bitte mindestens 2 Zeichen eingeben.');
    expect(queryProblem('a')).toBe('Bitte mindestens 2 Zeichen eingeben.');
    expect(queryProblem('a'.repeat(101))).toBe('Bitte höchstens 100 Zeichen eingeben.');
    expect(queryProblem('- /')).toBe('Bitte Buchstaben oder Ziffern eingeben.');
  });

  it('nennt den Grund einer Ablehnung, ohne den Begriff zu wiederholen', async () => {
    expect(await problemOf(429, { code: 'USAGE_LIMIT_EXCEEDED' })).toContain('Zu viele Suchen');
    expect(await problemOf(404, { code: 'NOT_FOUND' })).toContain('gibt es nicht mehr');
    expect(await problemOf(503, { code: 'RESTORE_IN_PROGRESS' })).toContain('Wartungsarbeiten');
    expect(await problemOf(503, { code: 'SECURITY_EVENT_NOT_RECORDED' })).toBe(
      'Die Suche ist gerade nicht möglich. Bitte später erneut versuchen.',
    );
    const refused = await problemOf(422, {
      code: 'VALIDATION_FAILED',
      errors: [{ field: 'query', code: 'INVALID_CHARACTERS' }],
    });
    expect(refused).toBe('Bitte Buchstaben oder Ziffern eingeben.');
    expect(refused).not.toContain('nea');
  });
});
