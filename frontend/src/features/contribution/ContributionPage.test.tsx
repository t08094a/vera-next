/**
 * Tests of the page „Beitragseinzug“ (009 US1 to US3, 027 US1 and US2; contracts/ui.md).
 */
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { holdAnswer, renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ContributionPage, contributionProblemText } from './ContributionPage';
import { ApiProblem } from '../../shared/api/client';
import { formatPerMille } from '../../shared/format/perMille';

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
  referenceDate: '2026-12-01',
  reductionCutoff: '2026-02-28',
  raisedCount: 0,
  archivedCount: 0,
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
    earliestReferenceDate: '2025-01-01',
    suggestedReferenceDate: '2025-12-31',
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
        reductionCutoff: '2026-02-28',
        formatVersions: ['pain.008.001.08', 'pain.008.001.02'],
        runs: [],
      },
      {
        start: '2025-01-01',
        end: '2025-12-31',
        label: '2025',
        premiumRate: null,
        reductionCutoff: '2025-02-28',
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
 * @param change values that replace the defaults
 * @returns the preview
 */
function preview(
  previousRuns: readonly unknown[] = [],
  change: Record<string, unknown> = {},
): Record<string, unknown> {
  return {
    fiscalYear: { start: '2026-01-01', end: '2026-12-31', label: '2026' },
    referenceDate: '2026-12-11',
    reductionCutoff: '2026-02-28',
    premiumRate: { perMille: '0.6', validFrom: '2026-01-01', validUntil: null, note: null },
    formatVersion: 'pain.008.001.08',
    dueDate: '2026-12-15',
    creditor: CREDITOR,
    debitCount: 2,
    debitSum: '120.60',
    listCount: 1,
    listSum: '60.00',
    archivedCount: 0,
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
        contributionBasis: '99500.00',
        contribution: '60.00',
        reason: 'NO_DIRECT_DEBIT',
      },
    ],
    raised: [],
    previousRuns,
    ...change,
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

  it('meldet, wenn die Angaben nicht geladen werden konnten', async () => {
    stubServer(server({ 'GET /api/contribution': { status: 500 } }));
    await renderPage(<ContributionPage />, 'Beitragseinzug');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('bietet den Stand, höchstens zwei Versionen und den Fälligkeitstag an', async () => {
    stubServer(server());

    await renderPage(<ContributionPage />, 'Beitragseinzug');

    expect(await screen.findByRole('radio', { name: 'Heute (11.12.2026)' })).toBeChecked();
    expect(screen.queryByLabelText('Wirtschaftsjahr')).toBeNull();
    expect(screen.getByRole('radio', { name: 'pain.008.001.08 (neueste)' })).toBeChecked();
    expect(screen.getAllByRole('radio', { name: /pain/ })).toHaveLength(2);
    const due = screen.getByLabelText('Fälligkeitstag');
    expect(due).toHaveValue('2026-12-15');
    expect(due).toHaveAttribute('min', '2026-12-15');
    expect(due).toHaveAttribute('max', '2027-01-10');
    expect(screen.getByText(/Prämiensatz 0,6 ‰/)).toBeVisible();
    expect(screen.getByText(/Beitrag 2026 Mandat 12345/)).toBeVisible();

    await userEvent.click(screen.getByRole('radio', { name: 'Bestimmter Tag' }));
    expect(screen.getByLabelText('Stand vom')).toHaveValue('2025-12-31');
    expect(screen.getAllByRole('radio', { name: /pain/ })).toHaveLength(1);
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
    expect(within(box).getByText('Barzahler (keine Einzugsermächtigung)')).toBeVisible();
    expect(within(box).getByText(/1 Namen von Kontoinhabern/)).toBeVisible();
    expect(
      within(box).getByRole('button', { name: 'Liste drucken / als PDF sichern' }),
    ).toBeVisible();
    expect(requests.find((r) => r.call === 'POST /api/contribution/preview')?.body).toEqual({
      referenceDate: '2026-12-11',
      formatVersion: 'pain.008.001.08',
      dueDate: '2026-12-15',
      confirmRepeat: false,
    });
    expect(
      within(box).getByRole('heading', { name: 'Vorschau Wirtschaftsjahr 2026, Stand 11.12.2026' }),
    ).toBeVisible();
    expect(within(box).getByText('Stichtag für Reduzierungen')).toBeVisible();
    expect(within(box).getByText('28.02.2026')).toBeVisible();
    for (const name of ['Gesamtsumme', 'Beitrag']) {
      expect(within(box).getByRole('columnheader', { name })).toHaveClass('amount');
    }
    expect(within(box).getByRole('cell', { name: '60,00 €' })).toHaveClass('amount');
    expect(within(box).queryByText('davon inzwischen archiviert')).toBeNull();
  });

  it('027: zeigt bei Abweichung beide Summen und druckt nur die gewählte Liste', async () => {
    const list = preview().list as Record<string, unknown>[];
    const raised = {
      mandateNumber: 12346,
      policyholder: 'Erika Mustermann',
      totalInsuredSum: '120000.00',
      contributionBasis: '150000.00',
      contribution: '90.00',
      payment: 'CASH',
    };
    stubServer(
      server({
        'POST /api/contribution/preview': {
          status: 200,
          body: preview([], {
            raised: [raised],
            list: [
              { ...list[0], totalInsuredSum: '120000.00', contributionBasis: '150000.00' },
              { ...list[0], mandateNumber: 12347 },
            ],
          }),
        },
      }),
    );
    const printed: string[] = [];
    vi.stubGlobal('print', () => {
      const sheets = [...document.querySelectorAll('.print-sheet')];
      printed.push(sheets.map((sheet) => sheet.textContent).join('|'));
    });
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));

    const box = await screen.findByRole('region', { name: 'Vorschau' });
    expect(
      within(box)
        .getAllByRole('heading', { level: 3 })
        .map((heading) => heading.textContent),
    ).toEqual(['Mandate mit höherer beitragsrelevanter Summe', 'Mandate ohne Lastschrift']);
    expect(within(box).getAllByText('beitragsrelevant: 150.000,00 €')).toHaveLength(1);
    expect(document.querySelector('.print-sheet')).toBeNull();

    const buttons = within(box).getAllByRole('button', { name: 'Liste drucken / als PDF sichern' });
    expect(buttons).toHaveLength(2);
    for (const button of buttons) {
      await userEvent.click(button);
    }

    expect(printed).toHaveLength(2);
    expect(printed[0]).toContain('Beitrag 2026: Mandate mit höherer beitragsrelevanter Summe');
    expect(printed[0]).not.toContain('Beitrag 2026: Mandate ohne Lastschrift');
    expect(printed[1]).toContain('Beitrag 2026: Mandate ohne Lastschrift');
    expect(printed[1]).not.toContain('Mandate mit höherer');
    for (const sheet of printed) {
      expect(sheet).toContain('Vertraulich – nur für den Beitragseinzug, danach vernichten');
    }
    expect(printed[1]).toContain('Reduzierungen nach dem 28.02.2026 senken den Beitrag nicht');
  });

  it('027: zieht rückwirkend ein; jede Änderung am Tag verwirft Vorschau und Bestätigung', async () => {
    const requests = stubServer(
      server({
        'POST /api/contribution/preview': {
          status: 200,
          body: preview([RUN], {
            fiscalYear: { start: '2025-01-01', end: '2025-12-31', label: '2025' },
            referenceDate: '2025-12-31',
            archivedCount: 3,
          }),
        },
      }),
    );
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('radio', { name: 'Bestimmter Tag' }));
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));

    const box = await screen.findByRole('region', { name: 'Vorschau' });
    expect(within(box).getByText('3 Mandate')).toBeVisible();
    expect(
      screen.getByRole('button', { name: 'Datei für 2025 erzeugen und herunterladen' }),
    ).toBeVisible();
    expect(requests.at(-1)?.body).toMatchObject({ referenceDate: '2025-12-31' });
    await userEvent.click(screen.getByLabelText(/Ich will trotzdem eine weitere Datei erzeugen/));

    fireEvent.change(screen.getByLabelText('Stand vom'), { target: { value: '2025-12-30' } });
    expect(screen.queryByRole('region', { name: 'Vorschau' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));
    expect(
      await screen.findByLabelText(/Ich will trotzdem eine weitere Datei erzeugen/),
    ).not.toBeChecked();
    expect(requests.at(-1)?.body).toMatchObject({ referenceDate: '2025-12-30' });

    expect(window.location.href).not.toContain('2025');
    expect(
      JSON.stringify([Object.entries(sessionStorage), Object.entries(localStorage)]),
    ).not.toContain('2025');
  });

  it('027: nennt den Stand früherer Dateien in Warnung und Tabelle', async () => {
    const before = { ...RUN, createdBy: 'kasse.b', referenceDate: null, sha256: 'b'.repeat(64) };
    const years = overview().fiscalYears as Record<string, unknown>[];
    stubServer(
      server({
        'GET /api/contribution': {
          status: 200,
          body: overview({ fiscalYears: [{ ...years[0], runs: [RUN, before] }, years[1]] }),
        },
        'POST /api/contribution/preview': { status: 200, body: preview([RUN, before]) },
      }),
    );
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));

    const box = await screen.findByRole('region', { name: 'Vorschau' });
    expect(within(box).getByText(/von kasse\.a, Stand 01\.12\.2026/)).toBeVisible();
    expect(within(box).getByText(/von kasse\.b, Stand am Tag der Erzeugung/)).toBeVisible();
    expect(screen.getByRole('columnheader', { name: 'Stand vom' })).toBeVisible();
    expect(screen.getByRole('cell', { name: '01.12.2026' })).toBeVisible();
    expect(screen.getByRole('cell', { name: 'Tag der Erzeugung' })).toBeVisible();
  });

  it('034: nennt in der Warnung alle Angaben je früherer Datei', async () => {
    const before = {
      ...RUN,
      createdBy: 'kasse.b',
      formatVersion: 'pain.008.001.02',
      dueDate: '2026-12-18',
      referenceDate: null,
      sha256: 'b'.repeat(64),
    };
    stubServer(
      server({ 'POST /api/contribution/preview': { status: 200, body: preview([RUN, before]) } }),
    );
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));

    const box = await screen.findByRole('region', { name: 'Vorschau' });
    expect(within(box).getByText(/von kasse\.a/)).toHaveTextContent(
      'von kasse.a, Stand 01.12.2026, Version pain.008.001.08, fällig am 15.12.2026 (2 Lastschriften, 120,60 €)',
    );
    expect(within(box).getByText(/von kasse\.b/)).toHaveTextContent(
      'von kasse.b, Stand am Tag der Erzeugung, Version pain.008.001.02, fällig am 18.12.2026 (2 Lastschriften, 120,60 €)',
    );
  });

  it('027: verlangt nach einer Änderung im Bestand eine neue Vorschau', async () => {
    stubServer(
      server({
        'POST /api/contribution/preview': { status: 200, body: preview() },
        'POST /api/contribution/file': {
          status: 409,
          body: { status: 409, code: 'PREVIEW_OUTDATED' },
        },
      }),
    );
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));
    await userEvent.click(
      await screen.findByRole('button', { name: 'Datei für 2026 erzeugen und herunterladen' }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Bitte die Vorschau erneut anzeigen und prüfen.',
    );
    expect(screen.queryByRole('region', { name: 'Vorschau' })).toBeNull();
  });

  it('027: verwirft eine Vorschau, die nach einem Wechsel des Tages eintrifft', async () => {
    stubServer(server({ 'POST /api/contribution/preview': { status: 200, body: preview() } }));
    const release = holdAnswer('POST /api/contribution/preview');
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));
    await userEvent.click(screen.getByRole('radio', { name: 'Bestimmter Tag' }));

    release();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Vorschau anzeigen' })).toBeEnabled();
    });
    expect(screen.queryByRole('region', { name: 'Vorschau' })).toBeNull();
    expect(screen.queryByRole('button', { name: /erzeugen und herunterladen/ })).toBeNull();
  });

  it('027: lädt nach einem abgewiesenen Tag die neuen Grenzen', async () => {
    const answers = server({
      'POST /api/contribution/preview': {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'referenceDate', code: 'OUT_OF_RANGE' }],
        },
      },
    });
    const live: Record<string, StubAnswer> = { ...answers };
    stubServer(live);
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('radio', { name: 'Bestimmter Tag' }));
    live['GET /api/contribution'] = {
      status: 200,
      body: overview({ today: '2027-01-01', earliestReferenceDate: '2026-01-01' }),
    };
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));

    expect(
      await screen.findByText(/Bitte einen Tag zwischen 01\.01\.2026 und heute/),
    ).toBeVisible();
    expect(screen.getByLabelText('Stand vom')).toHaveAttribute('min', '2026-01-01');
  });

  it('027: zeigt einen vom Server abgewiesenen Tag am Feld', async () => {
    stubServer(
      server({
        'POST /api/contribution/preview': {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [{ field: 'referenceDate', code: 'OUT_OF_RANGE' }],
          },
        },
      }),
    );
    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('radio', { name: 'Bestimmter Tag' }));
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));

    expect(
      await screen.findByText(/Bitte einen Tag zwischen 01\.01\.2025 und heute/),
    ).toBeVisible();
    fireEvent.change(screen.getByLabelText('Stand vom'), { target: { value: '2025-12-30' } });
    expect(screen.queryByText(/Bitte einen Tag zwischen/)).toBeNull();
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
    expect(await screen.findByText(/wurde bereits eine Datei erzeugt/)).toHaveTextContent(
      'Achtung: Für das Wirtschaftsjahr 2026 oder ein Wirtschaftsjahr, das sich damit überschneidet, wurde bereits eine Datei erzeugt. Wird auch die neue Datei eingereicht, können Beiträge doppelt eingezogen werden.',
    );
    const create = screen.getByRole('button', {
      name: 'Datei für 2026 erzeugen und herunterladen',
    });
    expect(create).toBeDisabled();
    expect(create).toHaveClass('primary');
    expect(screen.getByText(/wurde bereits eine Datei erzeugt/).parentElement).toHaveClass(
      'warning',
    );

    await userEvent.click(screen.getByLabelText(/Ich will trotzdem eine weitere Datei erzeugen/));
    await userEvent.click(create);

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/contribution/file')?.body).toEqual({
        referenceDate: '2026-12-11',
        formatVersion: 'pain.008.001.08',
        dueDate: '2026-12-15',
        confirmRepeat: true,
        expected: { debitCount: 2, debitSum: '120.60', listCount: 1, listSum: '60.00' },
      });
    });
    expect(await screen.findByText(/Die Datei wurde erzeugt und heruntergeladen/)).toHaveClass(
      'success',
    );
  });

  it('nennt auch ein überschneidendes Wirtschaftsjahr, wenn der Server die Bestätigung verlangt', async () => {
    stubServer(
      server({
        'POST /api/contribution/preview': { status: 200, body: preview() },
        'POST /api/contribution/file': {
          status: 409,
          body: { code: 'REPEAT_NOT_CONFIRMED' },
        },
      }),
    );

    await renderPage(<ContributionPage />, 'Beitragseinzug');
    await userEvent.click(await screen.findByRole('button', { name: 'Vorschau anzeigen' }));
    await userEvent.click(
      await screen.findByRole('button', { name: 'Datei für 2026 erzeugen und herunterladen' }),
    );

    expect(
      await screen.findByText(
        'Für dieses oder ein überschneidendes Wirtschaftsjahr gibt es schon eine Datei. Bitte die Vorschau erneut anzeigen und dort bestätigen, dass Sie eine weitere erzeugen wollen.',
      ),
    ).toBeVisible();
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
    expect(screen.getByRole('status')).toHaveClass('failure');
    expect(screen.getByRole('button', { name: 'Vorschau anzeigen' })).toHaveClass('primary');
  });

  it('übersetzt Codes und Promille', () => {
    expect(formatPerMille('0.6')).toBe('0,6 ‰');
    expect(
      contributionProblemText(new ApiProblem(409, 'NO_REDUCTION_CUTOFF', undefined, [])),
    ).toContain('kein Stichtag für Reduzierungen hinterlegt');
    expect(contributionProblemText(new ApiProblem(409, 'NO_DEBITS', undefined, []))).toContain(
      'Kein Mandat',
    );
    expect(contributionProblemText(new Error('x'))).toContain('nicht möglich');
  });
});
