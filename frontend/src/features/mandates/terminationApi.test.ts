/**
 * Tests of the requests and messages of terminations and revocations (030 tasks.md T015, T036;
 * contracts/ui.md: Meldungen).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { ApiProblem } from '../../shared/api/client';
import {
  problemText,
  removeErroneousTermination,
  revocationProblemText,
  revokeTermination,
  undoErroneousRevocation,
} from './terminationApi';

/** Path of the termination. */
const PATH = `/api/mandates/${MANDATE_ID}/termination`;

/**
 * A refusal at the receipt.
 *
 * @param code the code
 * @returns the error
 */
function refusal(code: string): ApiProblem {
  return new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field: 'receivedOn', code }]);
}

describe('terminationApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sendet Termin der Rücknahme und Bestätigung der Berichtigungen', async () => {
    const answer = { status: 200, body: testMandate({ version: 3 }) };
    const requests = stubServer({
      [`POST ${PATH}/revocation`]: answer,
      [`POST ${PATH}/error`]: answer,
      [`POST ${PATH}/revocation/error`]: answer,
    });

    await revokeTermination(testMandate(), '2026-04-02');
    await removeErroneousTermination(testMandate());
    await undoErroneousRevocation(testMandate());

    expect(requests).toEqual([
      { call: `POST ${PATH}/revocation`, body: { version: 2, receivedOn: '2026-04-02' } },
      { call: `POST ${PATH}/error`, body: { version: 2, confirmed: true } },
      {
        call: `POST ${PATH}/revocation/error`,
        body: { version: 2, confirmed: true, archivesImmediately: false },
      },
    ]);
  });

  it('nennt bei der Rücknahme eigene Gründe für einen falschen Termin', () => {
    expect(revocationProblemText(refusal('REQUIRED'))).toBe('Bitte das Eingangsdatum angeben.');
    expect(revocationProblemText(refusal('DATE_RANGE'))).toBe(
      'Das Eingangsdatum darf nicht in der Zukunft liegen.',
    );
    expect(revocationProblemText(refusal('BEFORE_TERMINATION'))).toBe(
      'Das Eingangsdatum darf nicht vor dem Eingang der Kündigung liegen.',
    );
    expect(problemText(refusal('DATE_RANGE'))).toMatch(/1\.1\. des Vorjahres/);
  });
});
