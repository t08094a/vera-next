/**
 * Tests of the mandate list (tasks.md T042, T072; FR-023, FR-053; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { MandateListPage } from './MandateListPage';

/** Session of a fully logged in person. */
const SESSION: StubAnswer = { status: 200, body: { step: 'AUTHENTICATED' } };

/** Path of the first page of active mandates. */
const ACTIVE = 'GET /api/mandates?status=ACTIVE&page=0&size=50';

/** Path of the first page of archived mandates. */
const ARCHIVED = 'GET /api/mandates?status=ARCHIVED&page=0&size=50';

/**
 * A page answer.
 *
 * @param items the lines
 * @param totalItems the number of all lines
 * @returns the answer
 */
function page(items: readonly Record<string, unknown>[], totalItems = items.length): StubAnswer {
  return { status: 200, body: { items, page: 0, size: 50, totalItems } };
}

/**
 * A line of the list.
 *
 * @param number the mandate number
 * @param extra further fields
 * @returns the line
 */
function line(number: number, extra: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: `id-${String(number)}`,
    mandateNumber: number,
    policyholderName: `Versicherungsnehmer ${String(number)}`,
    city: 'München',
    validFrom: '2026-01-01',
    status: 'ACTIVE',
    terminationEndsOn: null,
    terminationKind: null,
    ...extra,
  };
}

/**
 * Returns a row of the table.
 *
 * @param rows all rows
 * @param index the index
 * @returns the row
 */
function row(rows: readonly HTMLElement[], index: number): HTMLElement {
  const found = rows[index];
  if (found === undefined) {
    throw new Error(`no row ${String(index)}`);
  }
  return found;
}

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
      [ACTIVE]: page([]),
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
      [ACTIVE]: page([]),
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(await screen.findByText(/erste Anmeldung/)).toBeVisible();
  });

  it('zeigt bei leerer Liste einen Hinweis und „Neues Mandat“', async () => {
    stubServer({ 'GET /api/auth/session': SESSION, [ACTIVE]: page([]) });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(await screen.findByText(/noch keine aktiven Mandate/)).toBeVisible();
    expect(screen.getByRole('link', { name: 'Neues Mandat' })).toHaveAttribute(
      'href',
      '/mandate/neu',
    );
  });

  it('zeigt „Aus dem Altsystem übernehmen“ nur bei eingeschaltetem Import (024)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: page([]),
      'GET /api/legacy-import/status': { status: 200, body: { enabled: true } },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(
      await screen.findByRole('link', { name: 'Aus dem Altsystem übernehmen' }),
    ).toHaveAttribute('href', '/mandate/uebernahme');
  });

  it('versteckt den Link, solange der Import aus ist (024)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: page([]),
      'GET /api/legacy-import/status': { status: 200, body: { enabled: false } },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    expect(await screen.findByText(/noch keine aktiven Mandate/)).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Aus dem Altsystem übernehmen' })).toBeNull();
  });

  it('listet Mandate mit Nummer, Versicherungsnehmer, Ort, Gültig ab und Status', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: page([
        line(10000),
        line(10001, { terminationEndsOn: '2026-12-31', terminationKind: 'ORDINARY' }),
      ]),
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    const rows = await screen.findAllByRole('row');
    expect(rows).toHaveLength(3);
    const first = within(row(rows, 1));
    expect(first.getByRole('link', { name: '10000' })).toHaveAttribute('href', '/mandate/id-10000');
    expect(first.getByText('Versicherungsnehmer 10000')).toBeVisible();
    expect(first.getByText('01.01.2026')).toBeVisible();
    expect(first.getByText('aktiv')).toBeVisible();
    expect(within(row(rows, 2)).getByText('gekündigt zum 31.12.2026')).toBeVisible();
  });

  it('schaltet zwischen aktiven und archivierten Mandaten um', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: page([line(10000)]),
      [ARCHIVED]: page([
        line(10002, { status: 'ARCHIVED' }),
        line(10003, {
          status: 'ARCHIVED',
          terminationEndsOn: '2026-03-15',
          terminationKind: 'NON_PAYMENT',
        }),
      ]),
    });
    await renderPage(<MandateListPage />, 'Meine Mandate');
    await screen.findByText('Versicherungsnehmer 10000');
    expect(screen.getByRole('button', { name: 'Aktive' })).toHaveAttribute('aria-pressed', 'true');

    await userEvent.click(screen.getByRole('button', { name: 'Archivierte' }));

    expect(await screen.findByText('archiviert')).toBeVisible();
    expect(screen.getByText('ausgeschlossen zum 15.03.2026')).toBeVisible();
    expect(screen.queryByText('Versicherungsnehmer 10000')).toBeNull();
    expect(screen.getByRole('button', { name: 'Archivierte' })).toHaveAttribute(
      'aria-pressed',
      'true',
    );
    expect(requests.map((r) => r.call)).toContain(ARCHIVED);
  });

  it('blättert bei mehr als 50 Mandaten', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: page([line(10000)], 51),
      'GET /api/mandates?status=ACTIVE&page=1&size=50': page([line(10050)], 51),
    });
    await renderPage(<MandateListPage />, 'Meine Mandate');
    await screen.findByText('Seite 1 von 2');

    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByText('Versicherungsnehmer 10050')).toBeVisible();
    expect(requests.map((r) => r.call)).toContain('GET /api/mandates?status=ACTIVE&page=1&size=50');
  });

  it('meldet einen Fehler beim Laden ohne Mandatsdaten', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/Zu viele Abrufe/);
    });
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('meldet gesperrte Mandate während einer Wiederherstellung', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [ACTIVE]: { status: 503, body: { status: 503, code: 'RESTORE_IN_PROGRESS' } },
    });

    await renderPage(<MandateListPage />, 'Meine Mandate');

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Die Mandate sind wegen Wartungsarbeiten vorübergehend nicht verfügbar. Bitte versuchen Sie es später erneut.',
      );
    });
    expect(screen.queryByRole('table')).toBeNull();
  });
});
