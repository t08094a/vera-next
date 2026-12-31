/**
 * Tests of the mandate list (tasks.md T042, T072; FR-023, FR-053; contracts/ui.md) with filter,
 * status and order (028 tasks.md T031, T039, T044; 028 contracts/ui.md).
 */
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { Layout } from '../../app/Layout';
import { SessionProvider } from '../../app/SessionContext';
import { FIRST_REQUEST, LIST, listLine, listPage } from '../../test/mandateList';
import { holdAnswer, renderPage, stubServer, type StubAnswer } from '../../test/session';
import { MandateListProvider } from './MandateListContext';
import { MandateListPage } from './MandateListPage';
import { MandateListSection } from './MandateListSection';

/** Session of a fully logged in person. */
const SESSION: StubAnswer = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
};

/** The page with the choice of the application frame. */
const PAGE = (
  <MandateListProvider account="vp.a">
    <MandateListPage />
  </MandateListProvider>
);

/** The server of a test; its answer to the list can change. */
interface Server {
  /** Changes the answer to the list. */
  readonly answer: (answer: StubAnswer) => void;
  /** The bodies of the list requests. */
  readonly lists: () => unknown[];
}

/**
 * Starts the server.
 *
 * @param first the first answer to the list
 * @returns the server
 */
function serve(first: StubAnswer): Server {
  const answers: Record<string, StubAnswer> = { 'GET /api/auth/session': SESSION, [LIST]: first };
  const requests = stubServer(answers);
  /**
   * Changes the answer to the list.
   *
   * @param next the answer
   */
  const answer = (next: StubAnswer): void => {
    answers[LIST] = next;
  };
  /**
   * The list requests.
   *
   * @returns their bodies
   */
  const lists = (): unknown[] =>
    requests.filter((request) => request.call === LIST).map(({ body }) => body);
  return { answer, lists };
}

/**
 * The filter field.
 *
 * @returns the field
 */
function field(): HTMLElement {
  return screen.getByRole('textbox', { name: 'Mandate filtern' });
}

/**
 * Returns a row of the table.
 *
 * @param index the index
 * @returns the row
 */
function row(index: number): HTMLElement {
  const found = screen.getAllByRole('row')[index];
  if (found === undefined) {
    throw new Error(`no row ${String(index)}`);
  }
  return found;
}

describe('MandateListPage', () => {
  afterEach(() => {
    vi.useRealTimers();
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
      [LIST]: listPage([]),
    });

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText(/Letzte Anmeldung: 28\.11\.2026, 09:15/)).toBeVisible();
    expect(screen.getByText(/Fehlgeschlagene Anmeldeversuche seitdem: 2/)).toBeVisible();
  });

  it('nennt die erste Anmeldung', async () => {
    stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: { step: 'AUTHENTICATED', previousLogin: { at: null, failedAttemptsSince: 0 } },
      },
      [LIST]: listPage([]),
    });

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText(/erste Anmeldung/)).toBeVisible();
  });

  it('führt zu den Übergaben und weist auf ein wartendes Angebot hin (049)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [LIST]: listPage([]),
      'GET /api/mandates/transfers/count': { status: 200, body: { incoming: 1 } },
    });
    await renderPage(PAGE, 'Meine Mandate');

    expect(screen.getByRole('link', { name: 'Übergaben' })).toHaveAttribute(
      'href',
      '/mandate/uebergaben',
    );
    expect(
      await screen.findByText('Ihnen wird die Übergabe von Mandaten angeboten.'),
    ).toBeVisible();
  });

  it('führt zu den Fragen an die Geschäftsstelle und weist auf eine Antwort hin (050)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [LIST]: listPage([]),
      'GET /api/questions/count': { status: 200, body: { unread: 1 } },
    });
    await renderPage(PAGE, 'Meine Mandate');

    expect(screen.getByRole('link', { name: 'Fragen an die Geschäftsstelle' })).toHaveAttribute(
      'href',
      '/fragen',
    );
    expect(
      await screen.findByText('Die Geschäftsstelle hat Ihre Frage beantwortet oder abgeschlossen.'),
    ).toBeVisible();
  });

  it('zeigt bei leerer Liste einen Hinweis und „Neues Mandat“', async () => {
    stubServer({ 'GET /api/auth/session': SESSION, [LIST]: listPage([]) });

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText(/keine laufenden Mandate/)).toBeVisible();
    expect(screen.getByRole('link', { name: 'Neues Mandat' })).toHaveAttribute(
      'href',
      '/mandate/neu',
    );
  });

  it('zeigt „Aus dem Altsystem übernehmen“ nur bei eingeschaltetem Import (024)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [LIST]: listPage([]),
      'GET /api/legacy-import/status': { status: 200, body: { enabled: true } },
    });

    await renderPage(PAGE, 'Meine Mandate');

    expect(
      await screen.findByRole('link', { name: 'Aus dem Altsystem übernehmen' }),
    ).toHaveAttribute('href', '/mandate/uebernahme');
  });

  it('versteckt den Link, solange der Import aus ist (024)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      [LIST]: listPage([]),
      'GET /api/legacy-import/status': { status: 200, body: { enabled: false } },
    });

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText(/keine laufenden Mandate/)).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Aus dem Altsystem übernehmen' })).toBeNull();
  });

  it('listet Mandate mit allen Spalten', async () => {
    serve(
      listPage([
        listLine(10000),
        listLine(10001, {
          draft: true,
          terminationEndsOn: '2026-12-31',
          terminationKind: 'ORDINARY',
        }),
      ]),
    );

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText('2 Mandate')).toHaveAttribute('role', 'status');
    expect(screen.getByRole('region', { name: 'Mandatsliste' })).toHaveAttribute(
      'aria-busy',
      'false',
    );
    const cells = within(row(1)).getAllByRole('cell');
    expect(cells.map((cell) => cell.textContent)).toEqual([
      '10000',
      'Versicherungsnehmer 10000',
      '80331 München',
      '01.01.2026',
      '1.234.567,50 €',
      '21.12.2026',
      'aktiv',
    ]);
    expect(within(row(1)).getByRole('link', { name: '10000' })).toHaveAttribute(
      'href',
      '/mandate/id-10000',
    );
    expect(within(row(2)).getAllByRole('cell')[4]).toHaveTextContent(
      /^1\.234\.567,50 € \(Entwurf\)$/,
    );
    expect(within(row(2)).getByText('gekündigt zum 31.12.2026')).toBeVisible();
    expect(screen.getByRole('region', { name: 'Tabelle der Mandate' })).toHaveAttribute(
      'tabindex',
      '0',
    );
  });

  it('öffnet das Mandat über Name oder Nummer, sonst über nichts in der Zeile (031 FR-022)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      [LIST]: listPage([listLine(10000)]),
    });
    const router = createMemoryRouter(
      [
        { path: '/mandate', element: <SessionProvider>{PAGE}</SessionProvider> },
        { path: '/mandate/:id', element: <h1>Geöffnetes Mandat</h1> },
      ],
      { initialEntries: ['/mandate'] },
    );
    render(<RouterProvider router={router} />);
    const name = await screen.findByRole('link', { name: 'Versicherungsnehmer 10000' });
    const number = within(row(1)).getByRole('link', { name: '10000' });
    expect(name).toHaveAttribute('href', '/mandate/id-10000');
    expect(number).toHaveAttribute('href', '/mandate/id-10000');
    expect(within(row(1)).getAllByRole('link')).toHaveLength(2);
    const before = requests.length;

    // Each opening is logged as an access, so nothing may load a mandate in advance.
    for (const link of [name, number]) {
      await userEvent.hover(link);
      act(() => {
        link.focus();
      });
    }
    for (const cell of within(row(1)).getAllByRole('cell')) {
      await userEvent.click(cell);
    }
    await userEvent.click(row(1));
    expect(requests).toHaveLength(before);
    expect(router.state.location.pathname).toBe('/mandate');

    await userEvent.click(name);
    expect(await screen.findByRole('heading', { name: 'Geöffnetes Mandat' })).toBeVisible();
    expect(router.state.location.pathname).toBe('/mandate/id-10000');
  });

  it('zeigt den Status als Marke, je Zustand mit eigenem Rand (031 FR-010)', async () => {
    const ended = { terminationEndsOn: '2026-12-31', terminationKind: 'ORDINARY' };
    serve(
      listPage([
        listLine(10000),
        listLine(10001, ended),
        listLine(10002, { ...ended, status: 'ARCHIVED' }),
        listLine(10003, {
          status: 'ARCHIVED',
          terminationEndsOn: '2026-05-15',
          terminationKind: 'NON_PAYMENT',
        }),
      ]),
    );

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText('aktiv')).toHaveClass('badge', { exact: true });
    expect(within(row(2)).getByText('gekündigt zum 31.12.2026')).toHaveClass('badge terminated');
    expect(within(row(3)).getByText('archiviert')).toHaveClass('badge archived');
    expect(within(row(4)).getByText('ausgeschlossen zum 15.05.2026')).toHaveClass('badge archived');
  });

  it('blättert bei mehr als 50 Mandaten', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 51 }));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('Seite 1 von 2');
    expect(screen.getByRole('button', { name: 'Vorherige Seite' })).toBeDisabled();

    server.answer(listPage([listLine(10050)], { totalItems: 51, page: 1 }));
    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByText('Versicherungsnehmer 10050')).toBeVisible();
    expect(screen.getByText('Seite 2 von 2')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Nächste Seite' })).toBeDisabled();
    server.answer(listPage([listLine(10000)], { totalItems: 51 }));
    await userEvent.click(screen.getByRole('button', { name: 'Vorherige Seite' }));
    expect(await screen.findByText('Versicherungsnehmer 10000')).toBeVisible();
    expect(server.lists()).toEqual([FIRST_REQUEST, { ...FIRST_REQUEST, page: 1 }, FIRST_REQUEST]);
  });

  it('übernimmt eine andere Seite der Antwort ohne weiteren Abruf (FR-013)', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 101 }));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('Seite 1 von 3');

    // Meanwhile only one page is left.
    server.answer(listPage([listLine(10007)], { totalItems: 50, page: 0 }));
    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByText('Versicherungsnehmer 10007')).toBeVisible();
    expect(screen.getByRole('region', { name: 'Mandatsliste' })).toHaveAttribute(
      'aria-busy',
      'false',
    );
    expect(server.lists()).toHaveLength(2);
  });

  it('filtert 300 ms nach der letzten Eingabe und nennt die Anzahl (FR-004, FR-006)', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 340, totalInStatus: 340 }));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('340 Mandate');
    expect(field()).toHaveAccessibleDescription('Mandatsnummer, Name, Firma, PLZ oder Ort');
    expect(screen.queryByRole('button', { name: 'Filter zurücksetzen' })).toBeNull();

    server.answer(listPage([listLine(10042)], { totalItems: 12, totalInStatus: 340 }));
    vi.useFakeTimers();
    fireEvent.change(field(), { target: { value: 'hub' } });
    await act(() => vi.advanceTimersByTimeAsync(299));
    fireEvent.change(field(), { target: { value: ' huber ' } });
    await act(() => vi.advanceTimersByTimeAsync(299));
    expect(server.lists()).toHaveLength(1);
    await act(() => vi.advanceTimersByTimeAsync(1));

    expect(screen.getByText('12 von 340 Mandaten')).toHaveAttribute('role', 'status');
    expect(server.lists()).toEqual([FIRST_REQUEST, { ...FIRST_REQUEST, query: 'huber' }]);
    expect(field()).toHaveValue(' huber ');
  });

  it.each([
    ['h', 'Bitte mindestens 2 Zeichen eingeben.'],
    ['- /', 'Bitte Buchstaben oder Ziffern eingeben.'],
    ['x'.repeat(101), 'Bitte höchstens 100 Zeichen eingeben.'],
  ])('filtert nicht mit „%s“ und nennt den Grund (FR-003)', async (text, reason) => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');

    fireEvent.change(field(), { target: { value: text } });

    expect(await screen.findByRole('alert')).toHaveTextContent(reason);
    expect(field()).toHaveAttribute('aria-invalid', 'true');
    expect(field()).toHaveAccessibleDescription(new RegExp(`^${reason}`));
    expect(screen.getByText('Versicherungsnehmer 10000')).toBeVisible();
    expect(server.lists()).toEqual([FIRST_REQUEST]);
  });

  it('wählt jede Statusstufe und nennt leere Listen beim Namen (FR-005, FR-007)', async () => {
    const server = serve(listPage([]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('Sie haben keine laufenden Mandate.');
    const status = screen.getByRole('combobox', { name: 'Status' });
    expect(
      within(status)
        .getAllByRole('option')
        .map((option) => option.textContent),
    ).toEqual(['Laufende', 'Nur gekündigte', 'Archivierte', 'Alle']);

    await userEvent.selectOptions(status, 'Nur gekündigte');
    expect(await screen.findByText('Sie haben keine gekündigten Mandate.')).toBeVisible();
    await userEvent.selectOptions(status, 'Archivierte');
    expect(await screen.findByText('Sie haben keine archivierten Mandate.')).toBeVisible();
    await userEvent.selectOptions(status, 'Alle');
    expect(await screen.findByText('Sie haben noch keine Mandate.')).toBeVisible();
    expect(screen.queryByRole('table')).toBeNull();
    expect(server.lists()).toEqual(
      ['RUNNING', 'TERMINATED', 'ARCHIVED', 'ALL'].map((chosen) => ({
        ...FIRST_REQUEST,
        status: chosen,
      })),
    );
  });

  it('behält den Begriff beim Statuswechsel und setzt beides zurück (FR-007)', async () => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    await userEvent.click(screen.getByRole('button', { name: 'Versicherungsnehmer' }));

    server.answer(listPage([], { totalInStatus: 1 }));
    await userEvent.type(field(), 'huber{Enter}');
    expect(await screen.findByText('Kein Mandat passt zum Filter.')).toBeVisible();
    expect(screen.getByText('0 von 1 Mandaten')).toBeVisible();
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Status' }), 'Archivierte');
    const sorted = { ...FIRST_REQUEST, sort: 'POLICYHOLDER' };
    await waitFor(() => {
      expect(server.lists().at(-1)).toEqual({ ...sorted, query: 'huber', status: 'ARCHIVED' });
    });

    server.answer(listPage([listLine(10000)]));
    await userEvent.click(screen.getByRole('button', { name: 'Filter zurücksetzen' }));

    expect(await screen.findByText('1 Mandat')).toBeVisible();
    expect(field()).toHaveFocus();
    expect(field()).toHaveValue('');
    expect(screen.getByRole('combobox', { name: 'Status' })).toHaveValue('RUNNING');
    expect(server.lists().at(-1)).toEqual(sorted);
    expect(screen.queryByRole('button', { name: 'Filter zurücksetzen' })).toBeNull();
  });

  it('sortiert nach jeder Spalte, erneute Wahl kehrt um (FR-010, FR-011)', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 51 }));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('Seite 1 von 2');
    expect(screen.getByRole('columnheader', { name: 'Mandatsnummer' })).toHaveAttribute(
      'aria-sort',
      'ascending',
    );

    for (const [label, sort] of [
      ['Versicherungsnehmer', 'POLICYHOLDER'],
      ['PLZ und Ort', 'CITY'],
      ['Gültig ab', 'VALID_FROM'],
      ['Gesamtsumme', 'TOTAL_SUM'],
      ['Letzte Änderung', 'UPDATED_AT'],
      ['Status', 'STATUS'],
      ['Mandatsnummer', 'MANDATE_NUMBER'],
    ] as const) {
      const heading = screen.getByRole('columnheader', { name: label });
      const button = within(heading).getByRole('button', { name: label });

      await userEvent.click(button);
      expect(heading).toHaveAttribute('aria-sort', 'ascending');
      expect(heading).toHaveTextContent('▲');
      expect(server.lists().at(-1)).toEqual({ ...FIRST_REQUEST, sort });

      await userEvent.click(button);
      expect(heading).toHaveAttribute('aria-sort', 'descending');
      expect(heading).toHaveTextContent('▼');
      expect(server.lists().at(-1)).toEqual({ ...FIRST_REQUEST, sort, direction: 'DESC' });
      expect(document.querySelectorAll('[aria-sort]')).toHaveLength(1);
    }
  });

  it('beginnt nach dem Sortieren wieder auf der ersten Seite', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 51 }));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('Seite 1 von 2');
    server.answer(listPage([listLine(10050)], { totalItems: 51, page: 1 }));
    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));
    await screen.findByText('Seite 2 von 2');

    server.answer(listPage([listLine(10000)], { totalItems: 51 }));
    await userEvent.click(screen.getByRole('button', { name: 'PLZ und Ort' }));

    await screen.findByText('Seite 1 von 2');
    expect(server.lists().at(-1)).toEqual({ ...FIRST_REQUEST, sort: 'CITY' });
  });

  it('lässt die Liste beim Laden stehen und sagt es nach 1 s an (FR-021)', async () => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    server.answer(listPage([listLine(10002)]));
    const release = holdAnswer(LIST);
    vi.useFakeTimers();

    fireEvent.change(screen.getByRole('combobox', { name: 'Status' }), {
      target: { value: 'ALL' },
    });
    const section = screen.getByRole('region', { name: 'Mandatsliste' });
    expect(section).toHaveAttribute('aria-busy', 'true');
    expect(screen.getByText('wird aktualisiert …')).toBeVisible();
    expect(screen.getByText('Versicherungsnehmer 10000')).toBeVisible();
    await act(() => vi.advanceTimersByTimeAsync(999));
    expect(screen.queryByText('Liste wird geladen')).toBeNull();
    await act(() => vi.advanceTimersByTimeAsync(1));
    expect(screen.getByText('Liste wird geladen')).toHaveAttribute('role', 'status');

    release();
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(screen.getByText('Versicherungsnehmer 10002')).toBeVisible();
    expect(section).toHaveAttribute('aria-busy', 'false');
    expect(screen.queryByText('Liste wird geladen')).toBeNull();
  });

  it('zeigt nie die späte Antwort eines überholten Abrufs', async () => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    const direct = fetch;
    const release = holdAnswer(LIST);
    const status = screen.getByRole('combobox', { name: 'Status' });
    await userEvent.selectOptions(status, 'Archivierte');
    vi.stubGlobal('fetch', direct);
    server.answer(listPage([listLine(10002)]));
    await userEvent.selectOptions(status, 'Alle');
    await screen.findByText('Versicherungsnehmer 10002');

    server.answer(listPage([listLine(10003)]));
    await act(async () => {
      release();
      await new Promise((resolve) => setTimeout(resolve, 20));
    });

    expect(server.lists()).toHaveLength(3);
    expect(screen.getByText('Versicherungsnehmer 10002')).toBeVisible();
    expect(screen.queryByText('Versicherungsnehmer 10003')).toBeNull();
  });

  it('gilt nach schnellem Hin und Zurück erst mit der neuen Antwort als geladen', async () => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    const release = holdAnswer(LIST);
    const status = screen.getByRole('combobox', { name: 'Status' });
    const section = screen.getByRole('region', { name: 'Mandatsliste' });

    await userEvent.selectOptions(status, 'Alle');
    await userEvent.selectOptions(status, 'Laufende');
    expect(section).toHaveAttribute('aria-busy', 'true');

    server.answer(listPage([listLine(10004)]));
    release();
    expect(await screen.findByText('Versicherungsnehmer 10004')).toBeVisible();
    expect(section).toHaveAttribute('aria-busy', 'false');
  });

  it('meldet einen Fehler beim ersten Laden ohne Mandatsdaten', async () => {
    serve({ status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } });

    await renderPage(PAGE, 'Meine Mandate');

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    );
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('meldet gesperrte Mandate während einer Wiederherstellung', async () => {
    serve({ status: 503, body: { status: 503, code: 'RESTORE_IN_PROGRESS' } });

    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Mandate sind wegen Wartungsarbeiten vorübergehend nicht verfügbar. Bitte versuchen Sie es später erneut.',
    );
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('behält bei einem Fehler den vorigen Stand und sagt das (FR-014)', async () => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    server.answer({ status: 500, body: { status: 500, code: 'INTERNAL_ERROR' } });

    await userEvent.type(field(), 'huber');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Mandate konnten nicht geladen werden. Bitte später erneut versuchen. Die Liste zeigt noch den vorigen Stand.',
    );
    expect(screen.getByRole('alert')).not.toHaveTextContent('huber');
    expect(screen.getByText('Versicherungsnehmer 10000')).toBeVisible();
    expect(screen.getByText('1 Mandat')).toBeVisible();
  });

  it.each([
    [1, '1 Mandat konnte nicht gelesen werden und fehlt in dieser Liste.'],
    [3, '3 Mandate konnten nicht gelesen werden und fehlen in dieser Liste.'],
  ])('nennt %i unlesbare Mandate statt „Kein Mandat passt“ (FR-014)', async (count, text) => {
    const server = serve(listPage([listLine(10000)]));
    await renderPage(PAGE, 'Meine Mandate');
    await screen.findByText('1 Mandat');
    server.answer(listPage([], { totalInStatus: 1, unreadableItems: count }));

    await userEvent.type(field(), 'huber');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(screen.queryByText('Kein Mandat passt zum Filter.')).toBeNull();
  });

  it('zählt ohne Begriff auch unlesbare Mandate mit (FR-006, FR-014)', async () => {
    serve(listPage([], { totalItems: 0, totalInStatus: 1, unreadableItems: 1 }));
    await renderPage(PAGE, 'Meine Mandate');

    expect(await screen.findByText('1 Mandat')).toBeVisible();
    expect(screen.queryByText('0 Mandate')).toBeNull();
  });

  it('behält die Auswahl beim Wechsel der Seite und lädt neu (FR-013, SC-007)', async () => {
    const server = serve(listPage([listLine(10000)], { totalItems: 51 }));
    const router = createMemoryRouter(
      [
        {
          element: <Layout />,
          children: [
            { path: '/mandate', element: <MandateListPage /> },
            { path: '/konto', element: <h1>Zugang verwalten</h1> },
          ],
        },
      ],
      { initialEntries: ['/mandate'] },
    );
    render(
      <SessionProvider>
        <RouterProvider router={router} />
      </SessionProvider>,
    );
    await screen.findByText('Seite 1 von 2');
    await userEvent.click(screen.getByRole('button', { name: 'PLZ und Ort' }));
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Status' }), 'Alle');
    await userEvent.type(field(), 'huber');
    await screen.findByText('51 von 1 Mandaten');
    server.answer(listPage([listLine(10050)], { totalItems: 51, page: 1 }));
    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));
    await screen.findByText('Seite 2 von 2');
    const chosen = server.lists().at(-1);
    const count = server.lists().length;

    await act(() => router.navigate('/konto'));
    expect(screen.queryByText('Versicherungsnehmer 10050')).toBeNull();
    server.answer(listPage([listLine(10051)], { totalItems: 51, page: 1 }));
    await act(() => router.navigate('/mandate'));

    expect(await screen.findByText('Versicherungsnehmer 10051')).toBeVisible();
    expect(field()).toHaveValue('huber');
    expect(chosen).toEqual({
      query: 'huber',
      status: 'ALL',
      sort: 'CITY',
      direction: 'ASC',
      page: 1,
      size: 50,
    });
    // Longer than the pause after typing: the kept term does not start over on the first page.
    await act(() => new Promise((resolve) => setTimeout(resolve, 350)));
    expect(server.lists().slice(count)).toEqual([chosen]);
    expect(router.state.location.search).toBe('');
    expect(router.state.location.state).toBeNull();
    expect(JSON.stringify([localStorage, sessionStorage])).not.toContain('huber');
  });

  it('zeigt einem anderen Konto nie die Liste des vorigen (FR-017)', async () => {
    const server = serve(listPage([listLine(10000)]));
    const view = render(
      <MandateListProvider account="vp.a">
        <MandateListSection />
      </MandateListProvider>,
      { wrapper: MemoryRouter },
    );
    await screen.findByText('Versicherungsnehmer 10000');
    server.answer(listPage([]));

    view.rerender(
      <MandateListProvider account="vp.b">
        <MandateListSection />
      </MandateListProvider>,
    );

    expect(screen.queryByText('Versicherungsnehmer 10000')).toBeNull();
    expect(await screen.findByText('Sie haben keine laufenden Mandate.')).toBeVisible();
    expect(server.lists()).toHaveLength(2);
  });

  it('zeigt nach dem Verlassen der Seite keine späte Antwort (FR-017)', async () => {
    serve(listPage([listLine(10000)]));
    const release = holdAnswer(LIST);
    await renderPage(PAGE, 'Meine Mandate');
    const signal = vi
      .mocked(fetch)
      .mock.calls.find(([url]) => url === '/api/mandates/list')?.[1]?.signal;

    cleanup();
    release();
    await new Promise((resolve) => setTimeout(resolve, 20));

    expect(signal?.aborted).toBe(true);
    expect(document.body).not.toHaveTextContent('Versicherungsnehmer');
  });
});
