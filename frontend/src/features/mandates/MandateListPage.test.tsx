/**
 * Tests of the hint on the previous login (tasks.md T042, FR-053).
 */
import { screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { MandateListPage } from './MandateListPage';

describe('MandateListPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt vorherige Anmeldung und Fehlversuche seitdem', async () => {
    stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: {
          step: 'AUTHENTICATED',
          previousLogin: { at: '2026-11-28T08:15:00Z', failedAttemptsSince: 2 },
        },
      },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(await screen.findByText(/Letzte Anmeldung: 28\.11\.2026, 09:15/)).toBeVisible();
    expect(screen.getByText(/Fehlgeschlagene Anmeldeversuche seitdem: 2/)).toBeVisible();
  });

  it('nennt die erste Anmeldung', async () => {
    stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: { step: 'AUTHENTICATED', previousLogin: { at: null, failedAttemptsSince: 0 } },
      },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(await screen.findByText(/erste Anmeldung/)).toBeVisible();
  });
});
