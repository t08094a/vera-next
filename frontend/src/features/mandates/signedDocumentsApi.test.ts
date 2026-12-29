/**
 * Tests of the requests and messages of signed documents (044 tasks.md T013; FR-008, FR-034,
 * FR-037; contracts/ui.md: Meldungen).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { ApiProblem } from '../../shared/api/client';
import {
  documentName,
  documentProblemText,
  documentReadProblemText,
  downloadDocument,
  removeDocument,
  storeDocument,
  versionName,
  type SignedDocument,
} from './signedDocumentsApi';

/** Path of the documents. */
const PATH = `/api/mandates/${MANDATE_ID}/documents`;

/** ID of a document. */
const DOCUMENT_ID = 'D'.repeat(22);

/** A signed certificate. */
const CERTIFICATE: SignedDocument = {
  id: DOCUMENT_ID,
  kind: 'CERTIFICATE',
  versionNumber: 2,
  label: null,
  mediaType: 'application/pdf',
  bytes: 400_000,
  storedAt: '2026-12-29T10:00:00Z',
  removable: true,
  removableUntil: null,
};

/**
 * Reads the details of a recorded request.
 *
 * @param body the form data
 * @returns the parsed JSON
 */
async function detailsOf(body: unknown): Promise<unknown> {
  const part = (body as FormData).get('details') as Blob;
  expect(part.type).toBe('application/json');
  return JSON.parse(await part.text()) as unknown;
}

/**
 * A refusal at a field.
 *
 * @param field the field
 * @param code the code
 * @returns the error
 */
function refusal(field: string, code: string): ApiProblem {
  return new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field, code }]);
}

describe('signedDocumentsApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sendet Angaben als Teil, nie in der Adresse, und nie den Dateinamen', async () => {
    const requests = stubServer({ [`POST ${PATH}`]: { status: 201, body: CERTIFICATE } });
    const file = new File(['%PDF'], 'Vollmacht Mustermann.pdf', { type: 'application/pdf' });
    const details = { kind: 'OTHER', versionNumber: null, label: 'Vollmacht' } as const;

    await expect(storeDocument(testMandate(), details, file)).resolves.toEqual(CERTIFICATE);
    await storeDocument(testMandate({ status: 'ARCHIVED' }), details, file);

    expect(requests.map((request) => request.call)).toEqual([`POST ${PATH}`, `POST ${PATH}`]);
    expect(((requests[0]?.body as FormData).get('file') as File).name).toBe('dokument');
    expect(await detailsOf(requests[0]?.body)).toEqual({ ...details, confirmed: false });
    expect(await detailsOf(requests[1]?.body)).toEqual({ ...details, confirmed: true });
  });

  it('öffnet und entfernt über die Kennung', async () => {
    const requests = stubServer({
      [`GET ${PATH}/${DOCUMENT_ID}`]: { status: 200, body: {} },
      [`DELETE ${PATH}/${DOCUMENT_ID}`]: { status: 204 },
    });

    await downloadDocument(MANDATE_ID, DOCUMENT_ID);
    await removeDocument(MANDATE_ID, DOCUMENT_ID);

    expect(requests.map((request) => request.call)).toEqual([
      `GET ${PATH}/${DOCUMENT_ID}`,
      `DELETE ${PATH}/${DOCUMENT_ID}`,
    ]);
  });

  it('nennt Art, Bezeichnung und Version', () => {
    expect(documentName(CERTIFICATE)).toBe('Versicherungsschein, Version 2');
    expect(documentName({ ...CERTIFICATE, kind: 'RECEIPT', versionNumber: null })).toBe(
      'Empfangsbestätigung',
    );
    expect(
      documentName({ ...CERTIFICATE, kind: 'OTHER', label: 'Vollmacht', versionNumber: 1 }),
    ).toBe('Vollmacht, Version 1');
    expect(versionName({ number: 2, validFrom: '2027-01-01' })).toBe(
      'Version 2, gültig ab 01.01.2027',
    );
  });

  it.each([
    [refusal('file', 'SIZE'), 'Die Datei ist größer als 10 MB.'],
    [new ApiProblem(413, 'PAYLOAD_TOO_LARGE', undefined, []), 'Die Datei ist größer als 10 MB.'],
    [refusal('file', 'FORMAT'), 'Bitte ein PDF, JPEG oder PNG wählen.'],
    [refusal('file', 'UNREADABLE'), /beschädigt/],
    [refusal('file', 'DIMENSIONS'), /40 Megapixel/],
    [refusal('file', 'PAGES'), /mehr als 20 Seiten/],
    [refusal('file', 'PASSWORD'), /mit einem Passwort geschützt/],
    [refusal('file', 'ACTIVE_CONTENT'), /Bitte das Dokument neu scannen/],
    [refusal('label', 'REQUIRED'), 'Bitte eine Bezeichnung angeben.'],
    [refusal('label', 'LENGTH'), /höchstens 100 Zeichen/],
    [refusal('label', 'INVALID_CHARACTERS'), /unzulässige Zeichen/],
    [refusal('versionNumber', 'UNKNOWN'), 'Bitte eine abgeschlossene Version wählen.'],
    [new ApiProblem(409, 'ARCHIVED', undefined, []), /archivierten Mandat/],
    [new ApiProblem(409, 'DOCUMENT_LIMIT', undefined, []), /bereits 200 Dokumente/],
    [new ApiProblem(404, 'NOT_FOUND', undefined, []), /nicht mehr vorhanden/],
    [new ApiProblem(429, 'USAGE_LIMIT_EXCEEDED', undefined, []), /bereits 100 Dokumente/],
    [new TypeError('offline'), /konnte nicht verarbeitet werden/],
  ])('erklärt eine Ablehnung beim Ablegen: %s', (error, message) => {
    expect(documentProblemText(error)).toMatch(message);
  });

  it('erklärt einen misslungenen Abruf', () => {
    expect(documentReadProblemText(new ApiProblem(404, 'NOT_FOUND', undefined, []))).toMatch(
      /nicht mehr vorhanden/,
    );
    expect(
      documentReadProblemText(new ApiProblem(429, 'USAGE_LIMIT_EXCEEDED', undefined, [])),
    ).toMatch(/Zu viele Abrufe/);
    expect(documentReadProblemText(new ApiProblem(503, 'X', undefined, []))).toMatch(
      /konnte nicht geladen werden/,
    );
  });
});
