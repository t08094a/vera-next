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
  reductionCutoffs: [
    { month: 2, day: null, validFrom: '2000-01-01', validUntil: null, note: null },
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

  it('meldet, wenn die Einstellungen nicht geladen werden konnten', async () => {
    stubServer(server({ 'GET /api/admin/contribution/settings': { status: 500 } }));
    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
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
          reductionCutoffs: [
            { month: 2, day: null, validFrom: '2000-01-01', validUntil: null, note: null },
          ],
          confirmCollectedYears: false,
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
              { field: 'formatVersions[1].validUntil', code: 'BEFORE_START' },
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
    // The second version sent is the older one.
    const format = screen.getByRole('group', { name: 'pain.008.001.02' });
    expect(within(format).getByLabelText('Gültig bis (leer = offen)')).toHaveAccessibleDescription(
      'Das Ende darf nicht vor dem Beginn liegen.',
    );
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
    expect(screen.getByRole('status')).toHaveClass('failure');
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
              changes: [
                { field: 'PREMIUM_RATES', before: null, after: '0,6 ‰ ab 01.01.2026' },
                { field: 'REDUCTION_CUTOFFS', before: 'alt', after: '31.03. ab 01.01.2028' },
              ],
            },
          ],
        },
        'POST /api/admin/contribution/creditor-review': { status: 204 },
      }),
    );

    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');

    expect(await screen.findByText(/Prämiensätze: – → 0,6 ‰ ab 01.01.2026/)).toBeVisible();
    expect(
      screen.getByText('Stichtage für Reduzierungen: alt → 31.03. ab 01.01.2028'),
    ).toBeVisible();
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

  it('027: speichert geänderte Stichtage und zeigt Fehler am richtigen Eintrag', async () => {
    const requests = stubServer(
      server({
        'PUT /api/admin/contribution/settings': {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [{ field: 'reductionCutoffs[1].day', code: 'INVALID' }],
          },
        },
      }),
    );
    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Stichtag hinzufügen' }));
    const second = screen.getByRole('group', { name: 'Stichtag 2' });
    await userEvent.selectOptions(within(second).getByLabelText('Monat'), 'April');
    await userEvent.selectOptions(within(second).getByLabelText('Tag'), '31');
    await userEvent.type(within(second).getByLabelText('Vermerk (freiwillig)'), 'Satzung');
    await userEvent.click(screen.getByRole('button', { name: 'Einstellungen speichern' }));

    expect(await within(second).findByText(/Diesen Tag gibt es nicht in jedem Jahr/)).toBeVisible();
    const sent = requests.find((r) => r.call === 'PUT /api/admin/contribution/settings')?.body as {
      reductionCutoffs: unknown[];
    };
    expect(sent.reductionCutoffs[1]).toEqual({
      month: 4,
      day: 31,
      validFrom: `${String(new Date().getFullYear() + 1)}-01-01`,
      validUntil: null,
      note: 'Satzung',
    });
  });

  it('027: warnt bei schon erzeugter Datei und speichert erst mit Haken', async () => {
    const answers = server({
      'PUT /api/admin/contribution/settings': {
        status: 409,
        body: { status: 409, code: 'CUTOFF_CHANGE_NOT_CONFIRMED' },
      },
    });
    const requests = stubServer(answers);
    await renderPage(<ContributionSettingsPage />, 'Beitragseinzug');
    const row = await screen.findByRole('group', { name: 'Stichtag 1' });
    await userEvent.selectOptions(within(row).getByLabelText('Monat'), 'März');
    const save = screen.getByRole('button', { name: 'Einstellungen speichern' });
    await userEvent.click(save);

    expect(
      await screen.findByText(
        /gibt es schon eine Datei, und Ihre Änderung verschiebt oder entfernt/,
      ),
    ).toBeVisible();
    expect(within(row).getByLabelText('Monat')).toHaveDisplayValue('März');
    expect(screen.getByRole('alert')).toHaveClass('warning');
    expect(save).toHaveClass('primary');
    expect(save).toBeDisabled();

    // A further change of the cutoff may no longer need the confirmation: the server decides again.
    await userEvent.selectOptions(within(row).getByLabelText('Monat'), 'April');
    expect(screen.queryByRole('checkbox', { name: /trotzdem ändern/ })).toBeNull();
    await userEvent.click(save);

    await userEvent.click(
      await screen.findByRole('checkbox', { name: 'Ich will die Einstellungen trotzdem ändern.' }),
    );
    answers['PUT /api/admin/contribution/settings'] = {
      status: 200,
      body: { ...EMPTY, version: 1 },
    };
    await userEvent.click(save);

    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('gespeichert');
    });
    expect(screen.getByRole('status')).toHaveClass('success');
    expect(screen.queryByRole('checkbox', { name: /trotzdem ändern/ })).toBeNull();
    const sent = requests.filter((r) => r.call === 'PUT /api/admin/contribution/settings');
    expect(
      sent.map((r) => (r.body as { confirmCollectedYears: boolean }).confirmCollectedYears),
    ).toEqual([false, false, true]);
  });

  it('übersetzt die Fehlercodes je Feld', () => {
    expect(contributionErrorText('fiscalYearStart', 'INVALID')).toContain('01.01.');
    expect(contributionErrorText('remittance', 'TOO_LONG')).toContain('140');
    expect(contributionErrorText('creditor.iban', 'INVALID_CHECKSUM')).toContain('IBAN');
    expect(contributionErrorText('premiumRates[1].validFrom', 'OVERLAP')).toContain(
      'überschneidet',
    );
    expect(contributionErrorText('reductionCutoffs[1].validFrom', 'OVERLAP')).toBe(
      'Dieser Zeitraum überschneidet sich mit einem anderen Stichtag. Bitte beim früheren ein Ende eintragen.',
    );
    expect(contributionErrorText('reductionCutoffs[0].day', 'INVALID')).toBe(
      'Diesen Tag gibt es nicht in jedem Jahr. Für das Monatsende bitte „letzter Tag“ wählen.',
    );
    expect(contributionErrorText('reductionCutoffs[0].month', 'OUT_OF_RANGE')).toBe(
      'Bitte einen Monat wählen.',
    );
    expect(contributionErrorText('reductionCutoffs', 'TOO_MANY')).toBe('Höchstens 50 Stichtage.');
    expect(contributionErrorText('premiumRates', 'TOO_MANY')).toBe('Höchstens 50 Prämiensätze.');
    expect(contributionErrorText('reductionCutoffs[0].note', 'INVALID_CHARACTERS')).not.toContain(
      'SEPA',
    );
    expect(contributionErrorText('x', 'UNKNOWN')).toBe('Bitte die Angabe prüfen.');
  });
});
