/**
 * Tests of the request and the messages of the mandate list (028 FR-008, FR-017, FR-018; tasks.md
 * T030).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { REQUEST_FAILED_EVENT, REQUEST_SUCCEEDED_EVENT } from '../../shared/api/client';
import { FIRST_REQUEST, LIST, listPage } from '../../test/mandateList';
import { stubServer } from '../../test/session';
import { listMandates, listProblem, type MandateListRequest } from './mandateListApi';

/** A request without term. */
const REQUEST: MandateListRequest = {
  query: '',
  status: 'RUNNING',
  sort: 'MANDATE_NUMBER',
  direction: 'ASC',
  page: 0,
};

/**
 * The message of a failed request.
 *
 * @param status the status
 * @param code the problem code
 * @returns the message
 */
async function problemOf(status: number, code: string): Promise<string> {
  stubServer({ [LIST]: { status, body: { status, code } } });
  return listMandates({ ...REQUEST, query: 'huber' }, new AbortController().signal).then(
    () => 'kein Fehler',
    (error: unknown) => listProblem(error),
  );
}

describe('mandateListApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sendet Begriff und Auswahl nur im Rumpf, ohne Begriff null', async () => {
    const requests = stubServer({ [LIST]: listPage([]) });
    const { signal } = new AbortController();

    await listMandates(REQUEST, signal);
    await listMandates(
      { query: 'huber', status: 'ALL', sort: 'CITY', direction: 'DESC', page: 3 },
      signal,
    );

    expect(requests).toEqual([
      { call: LIST, body: FIRST_REQUEST },
      {
        call: LIST,
        body: { query: 'huber', status: 'ALL', sort: 'CITY', direction: 'DESC', page: 3, size: 50 },
      },
    ]);
  });

  it('bricht mit dem Signal ab', async () => {
    stubServer({ [LIST]: listPage([]) });
    const controller = new AbortController();

    await listMandates(REQUEST, controller.signal);

    expect(vi.mocked(fetch).mock.calls[0]?.[1]?.signal).toBe(controller.signal);
  });

  it('zählt für ein offenes Einstellungsformular nicht als gespeicherte Änderung (025)', async () => {
    const heard = vi.fn();
    window.addEventListener(REQUEST_SUCCEEDED_EVENT, heard);
    window.addEventListener(REQUEST_FAILED_EVENT, heard);

    stubServer({ [LIST]: listPage([]) });
    await listMandates(REQUEST, new AbortController().signal);
    await problemOf(429, 'USAGE_LIMIT_EXCEEDED');

    window.removeEventListener(REQUEST_SUCCEEDED_EVENT, heard);
    window.removeEventListener(REQUEST_FAILED_EVENT, heard);
    expect(heard).not.toHaveBeenCalled();
  });

  it('nennt den Grund einer Ablehnung, ohne den Begriff zu wiederholen', async () => {
    expect(await problemOf(429, 'USAGE_LIMIT_EXCEEDED')).toBe(
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    );
    expect(await problemOf(503, 'RESTORE_IN_PROGRESS')).toContain('Wartungsarbeiten');
    const other = await problemOf(422, 'VALIDATION_FAILED');
    expect(other).toBe('Die Mandate konnten nicht geladen werden. Bitte später erneut versuchen.');
    expect(listProblem(new TypeError('huber'))).toBe(other);
  });
});
