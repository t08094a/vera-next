/**
 * Tests of the page of the contribution settings (009 FR-004 to FR-007; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ContributionSettingsPage, contributionErrorText } from './ContributionSettingsPage';

/** Settings as shipped, never saved. */
const EMPTY = {
  version: 0,
  creditor: null,
  fiscalYearStart: '01-01',
  remittance: 'Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}',
  premiumRates: [],
  formatVersions: [
    { code: 'pain.008.001.02', validFrom: '2014-02-01', validUntil: '2026-11-14' },
    { code: 'pain.008.001.08', validFrom: '2023-11-17', validUntil: null },
  ],
  lastChangedAt: null,
  lastChangedBy: null,
  creditorNotice: null,
};

/**
 * Answers of the server.
 *
 * @param more further answers
 * @returns the answers
 */
function server(more: Record<string, StubAnswer> = {}): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'admin.a',
        roles: ['ADMINISTRATOR'],
        reauthenticatedUntil: '2099-01-01T00:00:00Z',
      },
    },
    'GET /api/admin/contribution/settings': { status: 200, body: EMPTY },
    'GET /api/admin/contribution/history': { status: 200, body: [] },
    ...more,
  };
}

describe('ContributionSettingsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('speichert Gläubiger, Wirtschaftsjahr, Prämiensatz und Versionen', async () => {
    const requests = stubServer(
      server({
        'PUT /api/admin/contribution/settings': { status: 200, body: { ...EMPTY, version: 1 } },
      }),
    );

    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');
    expect(
      await screen.findByLabelText('Beginn des Wirtschaftsjahres (Tag und Monat)'),
    ).toHaveValue('01.01.');
    await userEvent.type(
      screen.getByLabelText('Gläubiger-Identifikationsnummer'),
      'DE98ZZZ09999999999',
    );
    await userEvent.type(screen.getByLabelText('Name'), 'Brandversicherung Musterdorf');
    await userEvent.type(screen.getByLabelText('IBAN des Vereinskontos'), 'DE02120300000000202051');
    await userEvent.click(screen.getByRole('button', { name: 'Prämiensatz hinzufügen' }));
    const rate = screen.getByRole('group', { name: 'Prämiensatz 1' });
    await userEvent.type(within(rate).getByLabelText('Satz in ‰'), '0,6');
    await userEvent.clear(within(rate).getByLabelText('Gültig ab'));
    await userEvent.type(within(rate).getByLabelText('Gültig ab'), '2026-01-01');
    await userEvent.click(screen.getByRole('button', { name: 'Einstellungen speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'PUT /api/admin/contribution/settings')?.body).toEqual(
        {
          version: 0,
          creditor: {
            id: 'DE98ZZZ09999999999',
            name: 'Brandversicherung Musterdorf',
            iban: 'DE02120300000000202051',
            bic: null,
          },
          fiscalYearStart: '01-01',
          remittance: 'Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}',
          premiumRates: [
            { perMille: '0.6', validFrom: '2026-01-01', validUntil: null, note: null },
          ],
          formatVersions: [
            { code: 'pain.008.001.08', validFrom: '2023-11-17', validUntil: null },
            { code: 'pain.008.001.02', validFrom: '2014-02-01', validUntil: '2026-11-14' },
          ],
        },
      );
    });
  });

  it('zeigt abgewiesene Angaben am Feld, auch beim Prämiensatz', async () => {
    stubServer(
      server({
        'PUT /api/admin/contribution/settings': {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [
              { field: 'creditor.id', code: 'INVALID' },
              { field: 'premiumRates[0].perMille', code: 'OUT_OF_RANGE' },
            ],
          },
        },
      }),
    );

    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Prämiensatz hinzufügen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Einstellungen speichern' }));

    expect(await screen.findByText(/Keine gültige Gläubiger-Identifikationsnummer/)).toBeVisible();
    const rate = screen.getByRole('group', { name: 'Prämiensatz 1' });
    expect(within(rate).getByText(/größer als 0 und kleiner als 100 ‰/)).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
  });

  it('zeigt den Hinweis auf geänderte Gläubigerdaten und den Verlauf', async () => {
    const creditor = { id: 'DE98ZZZ09999999999', name: 'Verein', iban: '•••• ••20 51', bic: null };
    const requests = stubServer(
      server({
        'GET /api/admin/contribution/settings': {
          status: 200,
          body: {
            ...EMPTY,
            version: 2,
            creditor: { ...creditor, iban: 'DE02120300000000202051' },
            creditorNotice: {
              creditorVersion: 2,
              changedAt: '2026-12-10T08:00:00Z',
              changedBy: 'admin.b',
              before: null,
              after: creditor,
            },
          },
        },
        'GET /api/admin/contribution/history': {
          status: 200,
          body: [
            {
              occurredAt: '2026-12-10T08:00:00Z',
              userName: 'admin.b',
              changes: [{ field: 'PREMIUM_RATES', before: null, after: '0,6 ‰ ab 01.01.2026' }],
            },
          ],
        },
        'POST /api/admin/contribution/creditor-review': { status: 204 },
      }),
    );

    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');

    expect(await screen.findByText(/Prämiensätze: – → 0,6 ‰ ab 01.01.2026/)).toBeVisible();
    const box = screen.getByRole('region', { name: 'Geänderte Gläubigerdaten' });
    await userEvent.click(
      within(box).getByRole('button', { name: 'Geprüft: Die neuen Gläubigerdaten stimmen' }),
    );
    await waitFor(() => {
      expect(
        requests.find((r) => r.call === 'POST /api/admin/contribution/creditor-review')?.body,
      ).toEqual({ creditorVersion: 2 });
    });
  });

  it('übersetzt die Fehlercodes je Feld', () => {
    expect(contributionErrorText('fiscalYearStart', 'INVALID')).toContain('01.01.');
    expect(contributionErrorText('remittance', 'TOO_LONG')).toContain('140');
    expect(contributionErrorText('creditor.iban', 'INVALID_CHECKSUM')).toContain('IBAN');
    expect(contributionErrorText('premiumRates[1].validFrom', 'OVERLAP')).toContain(
      'überschneidet',
    );
    expect(contributionErrorText('x', 'UNKNOWN')).toBe('Bitte die Angabe prüfen.');
  });
});
