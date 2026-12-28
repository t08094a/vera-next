/**
 * Tests of the search for positions inside the application frame (026 US1 to US4; FR-001, FR-008 to
 * FR-013, FR-016, FR-019; tasks.md T016 to T020, T024, T031).
 */
import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Layout } from '../../app/Layout';
import { SessionProvider } from '../../app/SessionContext';
import { navigation } from '../../shared/api/client';
import { setScreenWidth } from '../../test/screenWidth';
import { LIST, listPage } from '../../test/mandateList';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { POSITION_ID, testHit } from '../../test/positionHits';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { MandateDetailPage } from '../mandates/MandateDetailPage';
import type { Mandate } from '../mandates/mandateFormValues';
import { MandateListPage } from '../mandates/MandateListPage';
import { MandateVersionPage } from '../mandates/MandateVersionPage';
import type { PositionHit } from './searchApi';

/** The search request. */
const SEARCH = 'POST /api/mandates/position-search';

/** ID of a second mandate. */
const OTHER_ID = 'BBBBBBBBBBBBBBBBBBBBBB';

/** The position of the second mandate. */
const OTHER_POSITION = 'QQQQQQQQQQQQQQQQQQQQQQ';

/** Label of the field on the list. */
const ALL = 'Positionen in allen Ihren Mandaten suchen';

/** A closed version. */
const VERSION = {
  number: 1,
  validFrom: '2026-01-01',
  closedAt: '2026-01-01T09:00:00Z',
  kind: 'NEW',
} as const;

/**
 * A position.
 *
 * @param id its ID
 * @param title its title
 * @returns the position
 */
function position(id: string, title: string): NonNullable<Mandate['positions']>[number] {
  return {
    id,
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title,
    amount: '10.00',
    quantity: '1',
    value: '10.00',
    hasPhoto: false,
  };
}

/** Both mandates with their positions. */
const MANDATES: Record<string, StubAnswer> = {
  'GET /api/auth/session': {
    status: 200,
    body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
  },
  [LIST]: listPage([]),
  [`GET /api/mandates/${MANDATE_ID}`]: {
    status: 200,
    body: testMandate({ positions: [position(POSITION_ID, 'Vario 724')], lastVersion: VERSION }),
  },
  [`GET /api/mandates/${OTHER_ID}`]: {
    status: 200,
    body: testMandate({
      id: OTHER_ID,
      mandateNumber: 10043,
      positions: [position(OTHER_POSITION, 'Traktor alt')],
      openVersion: { number: 2, startedAt: '2026-12-01T09:00:00Z' },
      lastVersion: VERSION,
    }),
  },
};

/** Hits in both mandates. */
const TWO_HITS = [
  testHit(),
  testHit({
    mandateId: OTHER_ID,
    mandateNumber: 10043,
    policyholderName: 'Maier, Karl',
    positionId: OTHER_POSITION,
    title: 'Traktor alt',
    matches: [],
    quantity: '2',
    state: 'DRAFT_ADDED',
  }),
];

/**
 * A successful answer.
 *
 * @param hits the hits
 * @param extra other values of the result
 * @returns the answer
 */
function found(hits: readonly PositionHit[], extra: object = {}): StubAnswer {
  return { status: 200, body: { total: hits.length, complete: true, hits, ...extra } };
}

/**
 * Opens the application frame with the pages of the mandates.
 *
 * @param path the first page
 * @param answers further answers of the server
 * @returns the requests and the router
 */
function open(
  path: string,
  answers: Record<string, StubAnswer>,
): { requests: StubRequest[]; router: ReturnType<typeof createMemoryRouter> } {
  const requests = stubServer({ ...MANDATES, ...answers });
  const router = createMemoryRouter(
    [
      {
        element: <Layout />,
        children: [
          { path: '/mandate', element: <MandateListPage /> },
          { path: '/mandate/neu', element: <h1>Neues Mandat</h1> },
          { path: '/mandate/:id', element: <MandateDetailPage /> },
          { path: '/mandate/:id/version/:number', element: <MandateVersionPage /> },
          { path: '/konto', element: <h1>Zugang verwalten</h1> },
        ],
      },
    ],
    { initialEntries: [path] },
  );
  render(
    <SessionProvider>
      <RouterProvider router={router} />
    </SessionProvider>,
  );
  return { requests, router };
}

/**
 * Enters a term and starts the search with Enter.
 *
 * @param label the label of the field
 * @param term the term
 */
async function searchFor(label: string, term: string): Promise<void> {
  const field = await screen.findByLabelText(label);
  await userEvent.clear(field);
  await userEvent.type(field, `${term}{Enter}`);
}

/**
 * The list of hits.
 *
 * @returns the section
 */
function list(): Promise<HTMLElement> {
  return screen.findByRole('region', { name: 'Gefundene Positionen' });
}

describe('Suche nach Positionen', () => {
  const scrolled = vi.fn();

  beforeEach(() => {
    Element.prototype.scrollIntoView = scrolled;
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    scrolled.mockReset();
  });

  it('sucht erst auf Auslösung und zeigt Treffer mit Mandat, Ort, Betrag und Fundstelle', async () => {
    const { requests } = open('/mandate', { [SEARCH]: found(TWO_HITS) });
    const field = await screen.findByLabelText(ALL);
    expect(field).toHaveAttribute('autocomplete', 'off');
    await userEvent.type(field, 'traktor');
    expect(requests.map((r) => r.call)).not.toContain(SEARCH);

    await userEvent.click(screen.getByRole('button', { name: 'Suchen' }));

    const hits = within(await list());
    expect(await hits.findByText('2 Treffer')).toHaveAttribute('role', 'status');
    expect(hits.getByRole('heading')).toHaveTextContent(
      'Suche nach „traktor“ in allen Ihren Mandaten',
    );
    const [first, second] = hits.getAllByRole('listitem');
    expect(first).toHaveTextContent('Vario 724');
    expect(first).toHaveTextContent('Mandat 10042, Huber, Anna');
    expect(first).toHaveTextContent('Maschinenhalle');
    expect(first).toHaveTextContent('45.000,00 €');
    expect(first).toHaveTextContent('Kennzeichen: NEA-AB 123');
    expect(first).not.toHaveTextContent('Entwurf');
    expect(second).toHaveTextContent('Entwurf – noch nicht abgeschlossen');
    expect(second).toHaveTextContent('2 × 45.000,00 €');
  });

  it('springt zur Position; die Liste bleibt offen, auch beim Wechsel des Mandats', async () => {
    const { requests, router } = open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'traktor');

    await userEvent.click(await screen.findByRole('link', { name: 'Vario 724' }));

    expect(await screen.findByRole('heading', { name: /^Mandat 10042 – / })).toBeVisible();
    const target = document.getElementById(`position-${POSITION_ID}`);
    await waitFor(() => {
      expect(target).toHaveFocus();
    });
    expect(target).toHaveTextContent('Gesuchte Position');
    expect(scrolled).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('link', { name: 'Vario 724' })).toHaveAttribute('aria-current', 'true');
    await userEvent.click(screen.getByRole('link', { name: 'Vario 724' }));
    expect(scrolled).toHaveBeenCalledTimes(2);

    await userEvent.click(screen.getByRole('link', { name: 'Traktor alt' }));

    expect(await screen.findByRole('heading', { name: /^Mandat 10043 – / })).toBeVisible();
    await waitFor(() => {
      expect(document.getElementById(`position-${OTHER_POSITION}`)).toHaveFocus();
    });
    expect(within(await list()).getAllByRole('listitem')).toHaveLength(2);
    await act(() => router.navigate('/mandate'));
    expect(await screen.findByLabelText(ALL)).toHaveValue('traktor');
    expect(within(await list()).getAllByRole('listitem')).toHaveLength(2);
    expect(requests.filter((r) => r.call === SEARCH)).toHaveLength(1);
  });

  it('sperrt die Treffer neben einem offenen Formular; beim Verlassen bleibt ein Entwurf (025)', async () => {
    const { requests, router } = open(`/mandate/${OTHER_ID}`, {
      [SEARCH]: found([testHit({ mandateId: OTHER_ID, versionNumber: 1 })]),
      'GET /api/drafts': { status: 200, body: { drafts: [] } },
      'PUT /api/drafts': {
        status: 200,
        body: { id: 'DDDDDDDDDDDDDDDDDDDDDD', savedAt: '2026-12-24T10:00:00Z' },
      },
    });
    await searchFor('Positionen im Entwurf dieses Mandats suchen', 'vario');
    await userEvent.click(screen.getByRole('button', { name: 'Ändern' }));
    await userEvent.type(await screen.findByLabelText(/^Titel/), ' neu');

    const hits = await list();
    expect(within(hits).getByRole('link', { name: 'Vario 724' })).not.toHaveAttribute('href');
    expect(within(hits).getByRole('button', { name: 'Trefferliste schließen' })).toBeDisabled();
    expect(within(hits).getByText('1 Treffer')).toBeVisible();
    // On a wide screen the list can still be read with the keyboard, below a form it cannot.
    expect(hits.tabIndex).toBe(0);
    act(() => {
      setScreenWidth(40);
    });
    expect(hits.tabIndex).toBe(-1);

    // For example with „back“ of the browser.
    await act(() => router.navigate('/mandate'));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'PUT /api/drafts')?.body).toMatchObject({
        form: 'POSITION',
        values: { title: 'Traktor alt neu' },
      });
    });
  });

  it('nimmt einen offenen Dialog nicht in das nächste Mandat mit', async () => {
    open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'traktor');
    await userEvent.click(await screen.findByRole('link', { name: 'Vario 724' }));
    await userEvent.click(
      await screen.findByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }),
    );
    expect(screen.getByRole('dialog', { name: 'Ausschluss wegen Nichtzahlung' })).toBeVisible();

    await userEvent.click(screen.getByRole('link', { name: 'Traktor alt' }));

    expect(await screen.findByRole('heading', { name: /^Mandat 10043 – / })).toBeVisible();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('zeigt das nächste Mandat weiter, wenn eine Änderung des vorigen erst dann endet', async () => {
    open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'traktor');
    await userEvent.click(await screen.findByRole('link', { name: 'Traktor alt' }));
    await screen.findByRole('heading', { name: /^Mandat 10043 – / });
    const server = globalThis.fetch;
    const uploads: ((response: Response) => void)[] = [];
    vi.stubGlobal('fetch', (input: string, init?: RequestInit) =>
      input.includes('/photo')
        ? new Promise<Response>((resolve) => {
            uploads.push(resolve);
          })
        : server(input, init),
    );
    await userEvent.upload(
      screen.getByLabelText('Foto hinzufügen'),
      new File(['x'], 'foto.png', { type: 'image/png' }),
    );
    await waitFor(() => {
      expect(uploads).toHaveLength(1);
    });
    await userEvent.click(screen.getByRole('link', { name: 'Vario 724' }));
    await screen.findByRole('heading', { name: /^Mandat 10042 – / });

    await act(async () => {
      uploads[0]?.(new Response(JSON.stringify(MANDATES[`GET /api/mandates/${OTHER_ID}`]?.body)));
      await new Promise((resolve) => setTimeout(resolve, 0));
    });

    expect(screen.getByRole('heading', { name: /^Mandat 10042 – / })).toBeVisible();
    expect(screen.queryByText('Mandat wird geladen …')).not.toBeInTheDocument();
  });

  it('hinterlässt nichts in Adresse, Verlauf und Browser-Speicher', async () => {
    const { router } = open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'geheimwort');
    await userEvent.click(await screen.findByRole('link', { name: 'Vario 724' }));

    expect(JSON.stringify(router.state.location)).not.toContain('geheimwort');
    expect(router.state.location.state).toBeNull();
    expect(router.createHref(router.state.location)).toBe(
      `/mandate/${MANDATE_ID}#position-${POSITION_ID}`,
    );
    expect(window.localStorage).toHaveLength(0);
    expect(window.sessionStorage).toHaveLength(0);
  });

  it('leert die Liste beim Verlassen des Bereichs und beim Schließen', async () => {
    const { router } = open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'traktor');
    await list();
    await act(() => router.navigate('/konto'));
    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
    await act(() => router.navigate('/mandate'));
    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
    expect(await screen.findByLabelText(ALL)).toHaveValue('');

    await searchFor(ALL, 'traktor');
    await userEvent.click(await screen.findByRole('button', { name: 'Trefferliste schließen' }));
    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
  });

  it('sucht im geöffneten Mandat nur dort und endet mit dessen Verlassen', async () => {
    const { requests, router } = open(`/mandate/${OTHER_ID}`, { [SEARCH]: found([]) });
    await searchFor('Positionen im Entwurf dieses Mandats suchen', 'anhänger');

    const hits = within(await list());
    expect(await hits.findByText(/Keine Position gefunden/)).toHaveTextContent(
      'Durchsucht wurde der Entwurf dieses Mandats. Mit „auch frühere Versionen“ suchen Sie auch in älteren Versionen.',
    );
    expect(screen.queryByLabelText('auch archivierte Mandate')).toBeNull();
    expect(requests.find((r) => r.call === SEARCH)?.body).toMatchObject({
      mandateId: OTHER_ID,
      versionNumber: null,
    });
    await act(() => router.navigate(`/mandate/${MANDATE_ID}`));
    await screen.findByRole('heading', { name: /^Mandat 10042 – / });
    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
  });

  it('bietet frühere Versionen nur an, wenn es welche gibt', async () => {
    open(`/mandate/${MANDATE_ID}`, { [SEARCH]: found([]) });
    await searchFor('Positionen in diesem Mandat suchen', 'anhänger');

    expect(screen.queryByLabelText('auch frühere Versionen')).toBeNull();
    const text = await within(await list()).findByText(/Keine Position gefunden/);
    expect(text).toHaveTextContent('Durchsucht wurde der aktuelle Stand dieses Mandats.');
    expect(text).not.toHaveTextContent('auch frühere Versionen');
  });

  it('sendet beide Auswahlen und nennt sie', async () => {
    const { requests } = open('/mandate', { [SEARCH]: found([]) });
    await userEvent.click(await screen.findByLabelText('auch archivierte Mandate'));
    await userEvent.click(screen.getByLabelText('auch frühere Versionen'));
    await searchFor(ALL, 'pflug');

    const hits = within(await list());
    expect(await hits.findByText(/Keine Position gefunden/)).toHaveTextContent(
      'alle Ihre aktiven und archivierten Mandate im aktuellen Stand und in früheren Versionen',
    );
    expect(hits.getByText('auch archivierte Mandate, auch frühere Versionen')).toBeVisible();
    expect(requests.find((r) => r.call === SEARCH)?.body).toMatchObject({
      includeArchived: true,
      includeEarlierVersions: true,
    });
  });

  it('zeigt eine unvollständige Suche nie als Fehlanzeige', async () => {
    open('/mandate', { [SEARCH]: found([], { complete: false }) });
    await searchFor(ALL, 'pflug');

    const hits = within(await list());
    expect(await hits.findByRole('alert')).toHaveTextContent('Das Ergebnis ist unvollständig');
    expect(hits.queryByText(/Keine Position gefunden/)).toBeNull();
  });

  it('bittet bei zu vielen Treffern um genaueres Suchen', async () => {
    open('/mandate', { [SEARCH]: found(TWO_HITS, { total: 201 }) });
    await searchFor(ALL, 'pflug');

    expect(await within(await list()).findByText(/Bitte genauer suchen/)).toHaveTextContent(
      'Mehr als 2 Treffer; gezeigt werden die ersten 2.',
    );
  });

  it('nennt Fehler am Feld, ohne zu suchen', async () => {
    const { requests } = open('/mandate', {});
    await searchFor(ALL, 'a');

    expect(screen.getByRole('alert')).toHaveTextContent('Bitte mindestens 2 Zeichen eingeben.');
    expect(screen.getByLabelText(ALL)).toHaveAccessibleDescription(/mindestens 2 Zeichen/);
    expect(requests.map((r) => r.call)).not.toContain(SEARCH);
  });

  it('meldet eine gescheiterte Suche', async () => {
    open('/mandate', {
      [SEARCH]: { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } },
    });
    await searchFor(ALL, 'pflug');

    const hits = within(await list());
    expect(await hits.findByRole('alert')).toHaveTextContent('Zu viele Suchen in kurzer Zeit.');
    expect(hits.queryByText(/Keine Position gefunden/)).toBeNull();
  });

  /**
   * Holds back the answers of searches, so a test decides when they arrive.
   *
   * @returns answers a waiting search by index with one hit of the given title
   */
  function holdBack(): (index: number, title: string) => Promise<void> {
    const answers: ((response: Response) => void)[] = [];
    const server = fetch;
    vi.stubGlobal('fetch', (url: string, init: RequestInit) =>
      url.endsWith('/position-search')
        ? new Promise<Response>((resolve) => answers.push(resolve))
        : server(url, init),
    );
    return async (index, title) => {
      await act(async () => {
        answers[index]?.(new Response(JSON.stringify(found([testHit({ title })]).body)));
        await new Promise((resolve) => setTimeout(resolve, 0));
      });
    };
  }

  it('verwirft eine verspätete Antwort nach neuer Suche und nach dem Schließen', async () => {
    open('/mandate', {});
    const answer = holdBack();
    await searchFor(ALL, 'erste');
    expect(within(await list()).getByRole('status')).toHaveTextContent('Suche läuft …');
    await searchFor(ALL, 'zweite');
    await answer(1, 'Neuer Treffer');
    await answer(0, 'Alter Treffer');
    expect(screen.getByRole('link', { name: 'Neuer Treffer' })).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Alter Treffer' })).toBeNull();

    await searchFor(ALL, 'dritte');
    await userEvent.click(screen.getByRole('button', { name: 'Trefferliste schließen' }));
    await answer(2, 'Später Treffer');
    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
  });

  it('verwirft eine Antwort, die erst nach dem Abmelden eintrifft', async () => {
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    open('/mandate', { 'POST /api/auth/logout': { status: 204 } });
    const answer = holdBack();
    await searchFor(ALL, 'geheim');

    await userEvent.click(screen.getByRole('button', { name: 'Abmelden' }));
    await waitFor(() => {
      expect(toLogin).toHaveBeenCalled();
    });
    await answer(0, 'Später Treffer');

    expect(screen.queryByRole('region', { name: 'Gefundene Positionen' })).toBeNull();
    expect(document.body).not.toHaveTextContent('Später Treffer');
    expect(document.body).not.toHaveTextContent('geheim');
    toLogin.mockRestore();
  });

  it('gibt den Fokus nach dem Schließen an das Suchfeld, sonst an die Seite', async () => {
    const { router } = open('/mandate', { [SEARCH]: found(TWO_HITS) });
    await searchFor(ALL, 'traktor');
    const close = await screen.findByRole('button', { name: 'Trefferliste schließen' });
    close.focus();
    await userEvent.keyboard('{Enter}');
    expect(screen.getByLabelText(ALL)).toHaveFocus();

    await searchFor(ALL, 'traktor');
    await list();
    await act(() => router.navigate('/mandate/neu'));
    await userEvent.click(screen.getByRole('button', { name: 'Trefferliste schließen' }));
    expect(screen.getByRole('main')).toHaveFocus();
  });

  it('zeigt eine Position, die der Filter der Liste ausblendet (029 FR-013)', async () => {
    const mandate = testMandate({
      positions: [position(POSITION_ID, 'Vario 724'), position(OTHER_POSITION, 'Pflug')],
    });
    open(`/mandate/${MANDATE_ID}`, {
      [`GET /api/mandates/${MANDATE_ID}`]: { status: 200, body: mandate },
      [SEARCH]: found([testHit()]),
    });
    await searchFor('Positionen in diesem Mandat suchen', 'vario');
    const link = await screen.findByRole('link', { name: 'Vario 724' });
    const target = document.getElementById(`position-${POSITION_ID}`);
    const field = screen.getByLabelText('Positionsliste filtern');

    await userEvent.type(field, 'pflug');
    await waitFor(() => {
      expect(target).toHaveClass('filtered-out');
    });
    await userEvent.click(link);
    expect(field).toHaveValue('');
    expect(target).not.toHaveClass('filtered-out');
    expect(target).toHaveFocus();
    expect(scrolled).toHaveBeenCalledTimes(1);

    // The same hit again, and a filter that keeps the position.
    await userEvent.type(field, 'pflug');
    await waitFor(() => {
      expect(target).toHaveClass('filtered-out');
    });
    await userEvent.click(link);
    expect(target).not.toHaveClass('filtered-out');
    await userEvent.type(field, 'vario');
    await screen.findByText(/^1 von 2 Positionen/);
    await userEvent.click(link);
    expect(field).toHaveValue('vario');
  });

  it('sagt, wenn die Position im geöffneten Stand fehlt', async () => {
    open(`/mandate/${MANDATE_ID}#position-${OTHER_POSITION}`, {});

    expect(await screen.findByText(/nicht mehr vorhanden/)).toHaveAttribute('role', 'alert');
    expect(scrolled).not.toHaveBeenCalled();
  });

  it('öffnet einen Treffer aus einer abgeschlossenen Version in dieser Version', async () => {
    const { content } = testMandate();
    open(`/mandate/${OTHER_ID}`, {
      [SEARCH]: found([
        testHit({
          mandateId: OTHER_ID,
          versionNumber: 1,
          state: 'NO_LONGER_INSURED',
          stateVersion: 1,
          stateDate: '2026-12-01',
        }),
      ]),
      [`GET /api/mandates/${OTHER_ID}/versions/1`]: {
        status: 200,
        body: {
          mandateNumber: 12345,
          version: {
            ...VERSION,
            totalSumNew: '10.00',
            totalSumPrevious: '0.00',
            summary: {
              positions: [],
              groups: [],
              buildings: [],
              values: [],
              totals: { before: '0.00', after: '10.00' },
            },
          },
          content,
          positions: [position(POSITION_ID, 'Vario 724')],
          groups: [],
          buildings: [],
        },
      },
    });
    await userEvent.click(await screen.findByLabelText('auch frühere Versionen'));
    await searchFor('Positionen im Entwurf dieses Mandats suchen', 'vario');
    const hits = within(await list());
    expect(await hits.findByRole('listitem')).toHaveTextContent(
      'nicht mehr versichert, zuletzt in Version 1; seit 01.12.2026',
    );

    await userEvent.click(hits.getByRole('link', { name: 'Vario 724' }));

    expect(await screen.findByRole('heading', { name: /^Version 1 / })).toBeVisible();
    await waitFor(() => {
      expect(document.getElementById(`position-${POSITION_ID}`)).toHaveFocus();
    });
    expect(screen.getByLabelText('Positionen in Version 1 suchen')).toBeVisible();
    expect(await list()).toBeVisible();
  });
});
