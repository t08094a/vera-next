/**
 * Tests of the page of the check limits (013 US3, FR-010, FR-011; contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { SumLimitsPage } from './SumLimitsPage';

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'admin.a',
        roles: ['ADMINISTRATOR'],
        reauthenticatedUntil,
      },
    },
    'GET /api/admin/organisation/sum-limits': {
      status: 200,
      body: {
        clearanceMaxPercent: '15',
        harvestClearanceMinPercent: '7.5',
        harvestClearanceMaxPercent: '30',
        versionValidFromMonths: 12,
        tractorValueLimit: '50000.00',
        maxPositions: 5000,
        firstMandateNumber: 30000,
        version: 0,
      },
    },
    'GET /api/admin/reference-values': {
      status: 200,
      body: {
        current: { yields: [], prices: null },
        status: [
          {
            source: 'YIELDS',
            lastOutcome: 'NOT_CONFIGURED',
            lastAttemptAt: null,
            lastAdoptedAt: null,
            lastRejection: null,
            stale: false,
          },
          {
            source: 'PRICES',
            lastOutcome: 'NOT_CONFIGURED',
            lastAttemptAt: null,
            lastAdoptedAt: null,
            lastRejection: null,
            stale: false,
          },
        ],
        priceHistory: [],
      },
    },
  };
}

/**
 * The field of the share.
 *
 * @returns the field
 */
function share(): HTMLElement {
  return screen.getByLabelText(/^Höchstanteil Aufräumungs- und Rettungskosten/);
}

describe('SumLimitsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('meldet, wenn die Referenzwerte nicht geladen werden konnten', async () => {
    stubServer({ ...server(), 'GET /api/admin/reference-values': { status: 500 } });
    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('meldet, wenn die Prüfgrenzen nicht geladen werden konnten', async () => {
    stubServer({ ...server(), 'GET /api/admin/organisation/sum-limits': { status: 500 } });
    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('zeigt die festen Grenzen und die Vorgabe 15 %', async () => {
    stubServer(server());

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(
      await screen.findByText(/Es gelten die Vorgaben von 15 % und 7,5 bis 30 %/),
    ).toBeVisible();
    expect(share()).toHaveValue('15');
    expect(screen.getByText(/höchstens 20 % der Gesamtsumme/)).toBeVisible();
    expect(screen.getByText(/Feuerwehrkosten mindestens 5.000 €/)).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Prüfgrenzen speichern' })).toBeDisabled();
  });

  it('speichert mit Komma und Version', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 200,
      body: {
        clearanceMaxPercent: '12.5',
        harvestClearanceMinPercent: '10',
        harvestClearanceMaxPercent: '25',
        versionValidFromMonths: 12,
        tractorValueLimit: '50000.00',
        maxPositions: 5000,
        firstMandateNumber: 30000,
        version: 1,
        lastChangedAt: '2030-01-02T10:00:00Z',
        lastChangedBy: 'admin.a',
      },
    };
    const requests = stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.clear(share());
    await userEvent.type(share(), '12,5');
    expect(screen.getByLabelText(/^Aufräumarbeiten im Erntewert: Untergrenze/)).toHaveValue('7,5');
    expect(screen.getByLabelText(/^Aufräumarbeiten im Erntewert: Obergrenze/)).toHaveValue('30');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Prüfgrenzen wurden gespeichert.',
    );
    const saved = requests.find((r) => r.call === 'PUT /api/admin/organisation/sum-limits');
    expect(saved?.body).toEqual({
      version: 0,
      clearanceMaxPercent: '12.5',
      harvestClearanceMinPercent: '7.5',
      harvestClearanceMaxPercent: '30',
      versionValidFromMonths: 12,
      tractorValueLimit: '50000.00',
      maxPositions: 5000,
      firstMandateNumber: 30000,
    });
    expect(share()).toHaveValue('12,5');
    expect(screen.getByRole('status')).toHaveClass('success');
    expect(screen.getByRole('button', { name: 'Prüfgrenzen speichern' })).toHaveClass('primary');
    expect(screen.getByText(/Zuletzt geändert am .* von admin.a/)).toBeVisible();
  });

  it('pflegt Höchstzahl der Positionen und erste Mandatsnummer (024)', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 200,
      body: {
        clearanceMaxPercent: '15',
        harvestClearanceMinPercent: '7.5',
        harvestClearanceMaxPercent: '30',
        versionValidFromMonths: 12,
        tractorValueLimit: '50000.00',
        maxPositions: 8000,
        firstMandateNumber: 40000,
        version: 1,
      },
    };
    const requests = stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    const positions = screen.getByLabelText(/^Höchstzahl der Positionen je Mandat/);
    const first = screen.getByLabelText(/^Erste Nummer neuer Mandate/);
    expect(positions).toHaveValue('5000');
    expect(first).toHaveValue('30000');
    await userEvent.clear(first);
    await userEvent.type(first, '300');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));
    expect(
      await screen.findByText('Bitte eine fünfstellige Zahl eingeben, zum Beispiel 30000.'),
    ).toBeVisible();

    await userEvent.clear(positions);
    await userEvent.type(positions, '8000');
    await userEvent.clear(first);
    await userEvent.type(first, '40000');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Prüfgrenzen wurden gespeichert.',
    );
    const saved = requests.find((r) => r.call === 'PUT /api/admin/organisation/sum-limits');
    expect(saved?.body).toMatchObject({ maxPositions: 8000, firstMandateNumber: 40000 });
  });

  it('zeigt Feldfehler des Servers am Feld', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'clearanceMaxPercent', code: 'OUT_OF_RANGE' }],
      },
    };
    stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.clear(share());
    await userEvent.type(share(), '51');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(
      await screen.findByText('Der Höchstanteil muss zwischen 1 und 50 % liegen.'),
    ).toBeVisible();
    expect(share()).toHaveAttribute('aria-invalid', 'true');
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const answers = server();
    answers['PUT /api/admin/organisation/sum-limits'] = {
      status: 409,
      body: { status: 409, code: 'STALE_VERSION' },
    };
    const requests = stubServer(answers);

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    await screen.findByText(/Es gelten die Vorgaben/);
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(/inzwischen geändert/);
    expect(screen.getByRole('status')).toHaveClass('failure');
    expect(
      requests.filter((r) => r.call === 'GET /api/admin/organisation/sum-limits'),
    ).toHaveLength(2);
  });
  it('zeigt Stand, Ablehnung, Hervorhebung und Verlauf der Referenzwerte', async () => {
    const issue = {
      issueMonth: '2026-09',
      calendarWeek: 39,
      editedOn: '2026-10-01',
      adoptedAt: '2026-10-03T05:15:00Z',
      prices: {
        WHEAT_BREAD: '18.40',
        MALTING_BARLEY: '21.00',
        FEED_BARLEY: '15.60',
        GRAIN_MAIZE: '17.90',
        RAPESEED: '46.20',
        SOYBEANS: '39.00',
      },
    };
    stubServer({
      ...server(),
      'GET /api/admin/reference-values': {
        status: 200,
        body: {
          current: {
            yields: [{ culture: 'GRAIN', harvestYear: 2026, yieldPerHectare: '69.9' }],
            prices: issue,
          },
          status: [
            {
              source: 'YIELDS',
              lastOutcome: 'ADOPTED',
              lastAttemptAt: '2026-12-03T05:15:00Z',
              lastAdoptedAt: '2026-12-03T05:15:00Z',
              lastRejection: null,
              stale: false,
            },
            {
              source: 'PRICES',
              lastOutcome: 'REJECTED',
              lastAttemptAt: '2026-12-03T05:15:00Z',
              lastAdoptedAt: '2026-10-03T05:15:00Z',
              lastRejection: { at: '2026-12-03T05:15:00Z', reason: 'ROW_MISSING', detail: null },
              stale: true,
            },
          ],
          priceHistory: [issue],
        },
      },
    });

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(
      await screen.findByText('Referenzerträge: Erntejahr 2026, übernommen am 03.12.2026.'),
    ).toBeVisible();
    expect(screen.getByText('Letzter Versuch 03.12.2026, Ergebnis: übernommen.')).toBeVisible();
    expect(
      screen.getByText('Referenzpreise: LfL-Preistelegramm 09/2026, übernommen am 03.10.2026.'),
    ).toBeVisible();
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Seit mehr als zwei Monaten keine neue Ausgabe übernommen.',
    );
    expect(screen.getByRole('alert')).toHaveClass('warning');
    expect(screen.getByRole('note')).toHaveTextContent(
      'Ausgabe abgelehnt am 03.12.2026: eine erwartete Zeile fehlt.',
    );
    const table = screen.getByRole('table', { name: /Verlauf der Referenzpreise/ });
    expect(table).toHaveTextContent('09/2026');
    expect(table).toHaveTextContent('18,40');
    expect(within(table).getByRole('columnheader', { name: 'B-Weizen' })).toHaveClass('amount');
    expect(within(table).getByRole('cell', { name: '18,40' })).toHaveClass('amount');
  });

  it('zeigt ausgeschaltete Abrufe', async () => {
    stubServer(server());

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');

    expect(await screen.findAllByText('Abruf ausgeschaltet.')).toHaveLength(2);
    expect(screen.getByText('Referenzpreise: noch keine Ausgabe übernommen.')).toBeVisible();
  });

  it('pflegt die Monate für „gültig ab“ einer Version (020 FR-019)', async () => {
    const requests = stubServer(server());

    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    const months = await screen.findByLabelText(/^„Gültig ab“ einer Version höchstens/);
    expect(months).toHaveValue('12');
    await userEvent.clear(months);
    await userEvent.type(months, '1,5');
    await userEvent.click(screen.getByRole('button', { name: 'Prüfgrenzen speichern' }));

    expect(
      await screen.findByText('Bitte eine ganze Zahl eingeben, zum Beispiel 12.'),
    ).toBeVisible();
    expect(requests.some((r) => r.call === 'PUT /api/admin/organisation/sum-limits')).toBe(false);
  });

  it('zeigt die Grenze für Schlepper im deutschen Format (021 FR-017)', async () => {
    stubServer(server());
    await renderPage(<SumLimitsPage />, 'Prüfgrenzen');
    expect(await screen.findByLabelText(/^Schlepper über/)).toHaveValue('50000,00');
  });
});
