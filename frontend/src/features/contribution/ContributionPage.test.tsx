/**
 * Tests of the page „Beitragseinzug“ (009 US1 to US3; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ContributionPage, contributionProblemText, formatPerMille } from './ContributionPage';
import { ApiProblem } from '../../shared/api/client';

/** The masked creditor. */
const CREDITOR = {
  id: 'DE98ZZZ09999999999',
  name: 'Brandversicherung Musterdorf',
  iban: '•••• •••• •••• •••• ••20 51',
  bic: null,
};

/** A file created before. */
const RUN = {
  createdAt: '2026-12-02T09:00:00Z',
  createdBy: 'kasse.a',
  formatVersion: 'pain.008.001.08',
  dueDate: '2026-12-15',
  debitCount: 2,
  debitSum: '120.60',
  listCount: 1,
  perMille: '0.6',
  sha256: 'a'.repeat(64),
  repeatConfirmed: false,
};

/**
 * The choice of the server.
 *
 * @param change values that replace the defaults
 * @returns the overview
 */
function overview(change: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    today: '2026-12-11',
    earliestDueDate: '2026-12-15',
    latestDueDate: '2027-01-10',
    creditor: CREDITOR,
    remittanceExample: 'Beitrag 2026 Mandat 12345',
    creditorNotice: null,
    creditorChecked: true,
    fiscalYears: [
      {
        start: '2026-01-01',
        end: '2026-12-31',
        label: '2026',
        premiumRate: { perMille: '0.6', validFrom: '2026-01-01', validUntil: null, note: null },
        formatVersions: ['pain.008.001.08', 'pain.008.001.02'],
        runs: [],
      },
      {
        start: '2025-01-01',
        end: '2025-12-31',
        label: '2025',
        premiumRate: null,
        formatVersions: ['pain.008.001.08'],
        runs: [],
      },
    ],
    ...change,
  };
}

/**
 * A preview.
 *
 * @param previousRuns files created before
 * @returns the preview
 */
function preview(previousRuns: readonly unknown[] = []): Record<string, unknown> {
  return {
    fiscalYear: { start: '2026-01-01', end: '2026-12-31', label: '2026' },
    premiumRate: { perMille: '0.6', validFrom: '2026-01-01', validUntil: null, note: null },
    formatVersion: 'pain.008.001.08',
    dueDate: '2026-12-15',
    creditor: CREDITOR,
    debitCount: 2,
    debitSum: '120.60',
    listCount: 1,
    listSum: '60.00',
    changedNames: 1,
    list: [
      {
        mandateNumber: 12346,
        policyholder: 'Erika Mustermann',
        street: 'Hauptstraße',
        houseNumber: '1',
        postalCode: '91000',
        city: 'Musterdorf',
        totalInsuredSum: '99500.00',
        contribution: '60.00',
        reason: 'NO_DIRECT_DEBIT',
      },
    ],
    previousRuns,
  };
}

/**
 * Answers of the server.
 *
 * @param more further answers
 * @param reauthenticatedUntil end of the renewed login
 * @returns the answers
 */
function server(
  more: Record<string, StubAnswer> = {},
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'kasse.a',
        roles: ['DIRECT_DEBIT'],
        reauthenticatedUntil,
      },
    },
    'GET /api/contribution': { status: 200, body: overview() },
    ...more,
  };
}

describe('ContributionPage', () => {
  beforeEach(() => {
    URL.createObjectURL = vi.fn(() => 'blob:datei');
    URL.revokeObjectURL = vi.fn();
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('bietet Wirtschaftsjahre, höchstens zwei Versionen und den Fälligkeitstag an', async () => {
    stubServer(server());

    await renderPage(<ContributionPage />, 'Beitragseinzug');

    const year = await screen.findByLabelText('Wirtschaftsjahr');
    expect(year).toHaveValue('2026-01-01');
    expect(screen.getByRole('radio', { name: 'pain.008.001.08 (neueste)' })).toBeChecked();
    expect(screen.getAllByRole('radio')).toHaveLength(2);
    const due = screen.getByLabelText('Fälligkeitstag');
    expect(due).toHaveValue('2026-12-15');
    expect(due).toHaveAttribute('min', '2026-12-15');
    expect(due).toHaveAttribute('max', '2027-01-10');
    expect(screen.getByText(/Prämiensatz 0,6 ‰/)).toBeVisible();
    expect(screen.getByText(/Beitrag 2026 Mandat 12345/)).toBeVisible();

    await userEvent.selectOptions(year, '2025-01-01');
    expect(screen.getAllByRole('radio')).toHaveLength(1);
    expect(screen.getByText(/kein Prämiensatz hinterlegt/)).toBeVisible();
  });

  it('zeigt die Vorschau mit Summen und der Liste für die Rechnung', async () => {
    const requests = stubServer(
      server({ 'POST /api/contribution/preview': { status: 200, body: preview() } }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));

    const box = await screen.findByRole('region', { name: 'Vorschau' });
    expect(within(box).getByText('2 Mandate, zusammen 120,60 €')).toBeVisible();
    expect(within(box).getByText('1 Mandate, zusammen 60,00 €')).toBeVisible();
    expect(within(box).getByText('Erika Mustermann')).toBeVisible();
    expect(within(box).getByText('keine Einzugsermächtigung')).toBeVisible();
    expect(within(box).getByText(/1 Namen von Kontoinhabern/)).toBeVisible();
    expect(
      within(box).getByRole('button', { name: 'Liste drucken / als PDF sichern' }),
    ).toBeVisible();
    expect(requests.find((r) => r.call === 'POST /api/contribution/preview')?.body).toEqual({
      fiscalYear: '2026-01-01',
      formatVersion: 'pain.008.001.08',
      dueDate: '2026-12-15',
      confirmRepeat: false,
    });
  });

  it('erzeugt die Datei erst nach Bestätigung, wenn es schon eine gibt', async () => {
    const requests = stubServer(
      server({
        'POST /api/contribution/preview': { status: 200, body: preview([RUN]) },
        'POST /api/contribution/file': { status: 200, body: {} },
      }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));
    expect(await screen.findByText(/wurde bereits am/)).toBeVisible();
    const create = screen.getByRole('button', { name: 'Datei erzeugen und herunterladen' });
    expect(create).toBeDisabled();

    await userEvent.click(screen.getByLabelText(/Ich will trotzdem eine weitere Datei erzeugen/));
    await userEvent.click(create);

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/contribution/file')?.body).toEqual({
        fiscalYear: '2026-01-01',
        formatVersion: 'pain.008.001.08',
        dueDate: '2026-12-15',
        confirmRepeat: true,
      });
    });
    expect(await screen.findByText(/Die Datei wurde erzeugt und heruntergeladen/)).toBeVisible();
  });

  it('sperrt die Datei bei geänderten Gläubigerdaten, bis die Prüfung bestätigt ist', async () => {
    const notice = {
      creditorVersion: 3,
      changedAt: '2026-12-10T08:00:00Z',
      changedBy: 'admin.a',
      before: { ...CREDITOR, iban: '•••• •••• •••• •••• ••99 99' },
      after: CREDITOR,
    };
    const requests = stubServer(
      server({
        'GET /api/contribution': {
          status: 200,
          body: overview({ creditorNotice: notice, creditorChecked: false }),
        },
        'POST /api/contribution/creditor-review': { status: 204 },
      }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');
    const box = await screen.findByRole('region', { name: 'Geänderte Gläubigerdaten' });
    expect(within(box).getByText(/••99 99/)).toBeVisible();
    expect(screen.getByRole('button', { name: 'Vorschau anzeigen' })).toBeDisabled();

    await userEvent.click(
      within(box).getByRole('button', { name: 'Geprüft: Die neuen Gläubigerdaten stimmen' }),
    );
    await waitFor(() => {
      expect(
        requests.find((r) => r.call === 'POST /api/contribution/creditor-review')?.body,
      ).toEqual({ creditorVersion: 3 });
    });
  });

  it('sagt der ändernden Person, dass eine andere prüfen muss', async () => {
    stubServer(
      server({
        'GET /api/contribution': { status: 200, body: overview({ creditorChecked: false }) },
      }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');

    expect(await screen.findByText(/Die Gläubigerdaten wurden von Ihnen geändert/)).toBeVisible();
    expect(screen.getByRole('button', { name: 'Vorschau anzeigen' })).toBeDisabled();
  });

  it('meldet abgewiesene Auswahl mit verständlichem Grund', async () => {
    stubServer(
      server({
        'POST /api/contribution/preview': {
          status: 409,
          body: { status: 409, code: 'DUE_DATE_NOT_ALLOWED' },
        },
      }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));

    expect(await screen.findByRole('status')).toHaveTextContent('zweite Bankgeschäftstag ab heute');
  });

  it('übersetzt Codes und Promille', () => {
    expect(formatPerMille('0.6')).toBe('0,6 ‰');
    expect(contributionProblemText(new ApiProblem(409, 'NO_DEBITS', undefined, []))).toContain(
      'Kein Mandat',
    );
    expect(contributionProblemText(new Error('x'))).toContain('nicht möglich');
  });
});
