/**
 * Tests of the requests and messages of letters (030 tasks.md T029; FR-010 to FR-015;
 * contracts/ui.md: Meldungen).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { ApiProblem } from '../../shared/api/client';
import {
  downloadLetter,
  downloadProblemText,
  letterDetails,
  letterProblemText,
  prepareLetter,
  removeLetter,
  storeLetter,
  withLetter,
} from './lettersApi';
import * as photoResize from './photoResize';

/** Path of the letter of the first termination. */
const PATH = `/api/mandates/${MANDATE_ID}/terminations/1/letters/termination`;

/** The letter of the first termination. */
const PLACE = { number: 1, kind: 'termination' } as const;

/**
 * A file.
 *
 * @param type the content type
 * @param bytes the size
 * @returns the file
 */
function file(type: string, bytes = 10): File {
  return new File([new Uint8Array(bytes)], 'Sterbefall Mustermann.pdf', { type });
}

/**
 * A refusal at the field of the letter.
 *
 * @param code the code
 * @returns the error
 */
function refusal(code: string): ApiProblem {
  return new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field: 'letter', code }]);
}

describe('lettersApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('nennt Kündigung, Art und Version in der Adresse, aber nie den Dateinamen', async () => {
    const requests = stubServer({
      [`PUT ${PATH}?version=2`]: { status: 200, body: testMandate({ version: 3 }) },
      [`DELETE ${PATH}?version=2`]: { status: 200, body: testMandate({ version: 3 }) },
      [`GET ${PATH}`]: { status: 200, body: {} },
    });

    await expect(
      storeLetter(testMandate(), PLACE, file('application/pdf')),
    ).resolves.toHaveProperty('version', 3);
    await removeLetter(testMandate(), PLACE);
    await downloadLetter(testMandate(), PLACE);

    expect(requests.map((request) => request.call)).toEqual([
      `PUT ${PATH}?version=2`,
      `DELETE ${PATH}?version=2`,
      `GET ${PATH}`,
    ]);
    const calls = JSON.stringify(
      vi
        .mocked(fetch)
        .mock.calls.map(([url, init]) => [url, [...new Headers(init?.headers).entries()]]),
    );
    expect(calls).not.toContain('Sterbefall');
    expect(calls).toContain('application/pdf');
  });

  it('bestätigt nur am archivierten Mandat', async () => {
    const requests = stubServer({});

    await expect(
      storeLetter(testMandate({ status: 'ARCHIVED' }), PLACE, file('image/jpeg')),
    ).rejects.toThrow();

    expect(requests[0]?.call).toBe(`PUT ${PATH}?version=2&confirmed=true`);
  });

  it('prüft Format und Größe vor dem Senden und verkleinert nur Bilder', async () => {
    const shrink = vi
      .spyOn(photoResize, 'shrinkPhoto')
      .mockResolvedValue(new Blob(['klein'], { type: 'image/jpeg' }));
    const tooLarge = 10 * 1024 * 1024 + 1;

    expect(await prepareLetter(file('image/heic'))).toEqual({
      problem: 'Bitte ein PDF, JPEG oder PNG wählen.',
    });
    expect(await prepareLetter(file('application/pdf', tooLarge))).toEqual({
      problem: 'Die Datei ist größer als 10 MB.',
    });
    expect(await prepareLetter(file('application/pdf', tooLarge - 1))).toHaveProperty('content');
    expect(shrink).not.toHaveBeenCalled();
    const image = file('image/png', tooLarge);
    expect(await prepareLetter(image)).toHaveProperty('content.type', 'image/jpeg');
    expect(shrink).toHaveBeenCalledWith(image, 3500);
  });

  it.each([
    [refusal('SIZE'), 'Die Datei ist größer als 10 MB.'],
    [refusal('FORMAT'), 'Bitte ein PDF, JPEG oder PNG wählen.'],
    [refusal('UNREADABLE'), 'Die Datei ist beschädigt oder lässt sich nicht lesen.'],
    [refusal('DIMENSIONS'), 'Das Bild hat mehr als 40 Megapixel.'],
    [refusal('PAGES'), 'Das PDF hat mehr als 20 Seiten.'],
    [refusal('PASSWORD'), /mit einem Passwort geschützt/],
    [refusal('ACTIVE_CONTENT'), /Skripte, Anhänge oder automatische Aktionen/],
    [new ApiProblem(413, 'PAYLOAD_TOO_LARGE', undefined, []), 'Die Datei ist größer als 10 MB.'],
    [
      new ApiProblem(415, 'UNSUPPORTED_MEDIA_TYPE', undefined, []),
      'Bitte ein PDF, JPEG oder PNG wählen.',
    ],
    [new ApiProblem(429, 'USAGE_LIMIT_EXCEEDED', undefined, []), /100 Schreiben/],
    [new ApiProblem(409, 'STALE_VERSION', undefined, []), /inzwischen geändert/],
    [new Error('offline'), /konnte nicht verarbeitet werden/],
  ])('übersetzt Ablehnungen: %s', (error, message) => {
    expect(letterProblemText(error)).toMatch(message);
  });

  it('nennt beim Öffnen die Grenze der Abrufe, nicht die der Ablagen', () => {
    const limited = new ApiProblem(429, 'USAGE_LIMIT_EXCEEDED', undefined, []);
    const missing = new ApiProblem(404, 'NOT_FOUND', undefined, []);

    expect(downloadProblemText(limited)).toBe(
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    );
    expect(downloadProblemText(missing)).toMatch(/nicht mehr hinterlegt/);
  });

  it('behält den erfassten Vorgang, wenn nur das Schreiben scheitert (FR-012)', async () => {
    stubServer({
      [`PUT ${PATH}?version=2`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'letter', code: 'PAGES' }],
        },
      },
    });
    const terminated = testMandate();

    expect(await withLetter(terminated, PLACE, undefined)).toEqual({ mandate: terminated });
    expect(await withLetter(terminated, PLACE, file('application/pdf'))).toEqual({
      mandate: terminated,
      problem:
        'Die Kündigung ist erfasst. Nur das Schreiben fehlt noch: Das PDF hat mehr als 20 Seiten. Es lässt sich nachreichen.',
    });
  });

  it('nennt Format und Größe', () => {
    const letter = { storedAt: '2026-11-29T10:00:00Z', removableUntil: null };
    expect(letterDetails({ ...letter, mediaType: 'application/pdf', bytes: 419_431 })).toBe(
      'PDF, 0,4 MB',
    );
    expect(letterDetails({ ...letter, mediaType: 'image/jpeg', bytes: 900 })).toBe('Bild, 0,1 MB');
  });
});
