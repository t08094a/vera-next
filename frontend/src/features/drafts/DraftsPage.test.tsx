/**
 * Tests of the page „Meine Entwürfe“ (025 US2, FR-006, FR-007).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import type { DraftSummary } from './draftsApi';
import { DraftsPage } from './DraftsPage';

/** Drafts of the list, newest first. */
const DRAFTS: DraftSummary[] = [
  {
    id: 'PPPPPPPPPPPPPPPPPPPPPP',
    form: 'POSITION',
    mandateId: 'MMMMMMMMMMMMMMMMMMMMMM',
    objectId: 'OOOOOOOOOOOOOOOOOOOOOO',
    mandateNumber: 30012,
    policyholder: 'Erika Mustermann',
    subject: 'Pflug',
    state: 'OPEN',
    savedAt: '2026-12-23T13:05:00Z',
  },
  {
    id: 'NNNNNNNNNNNNNNNNNNNNNN',
    form: 'MANDATE_CREATE',
    mandateId: null,
    objectId: null,
    mandateNumber: null,
    policyholder: 'Hof Neu',
    subject: null,
    state: 'OPEN',
    savedAt: '2026-12-20T09:00:00Z',
    unchangedDays: 3,
  },
  {
    id: 'AAAAAAAAAAAAAAAAAAAAAB',
    form: 'MANDATE_EDIT',
    mandateId: 'MMMMMMMMMMMMMMMMMMMMMN',
    objectId: null,
    mandateNumber: 30013,
    policyholder: 'Max Muster',
    subject: null,
    state: 'MANDATE_ARCHIVED',
    savedAt: '2026-12-19T09:00:00Z',
  },
];

/**
 * Renders the page.
 *
 * @returns the router
 */
function renderPage(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      { path: '/entwuerfe', element: <DraftsPage /> },
      { path: '/mandate/:id', element: <h1>Mandat</h1> },
    ],
    { initialEntries: ['/entwuerfe'] },
  );
  render(<RouterProvider router={router} />);
  return router;
}

/**
 * One row of the table.
 *
 * @param rows the rows
 * @param index the index
 * @returns the row
 */
function rowAt(rows: readonly HTMLElement[], index: number): HTMLElement {
  const row = rows[index];
  if (row === undefined) {
    throw new Error(`no row ${String(index)}`);
  }
  return row;
}

describe('DraftsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Formular, Mandat, Gegenstand, Zeit und Zustand, neueste zuerst', async () => {
    stubServer({ 'GET /api/drafts': { status: 200, body: { drafts: DRAFTS } } });
    renderPage();

    const rows = await screen.findAllByRole('row');
    expect(rows).toHaveLength(4);
    expect(rows[1]).toHaveTextContent('Position bearbeiten');
    expect(rows[1]).toHaveTextContent('30012 Erika Mustermann');
    expect(rows[1]).toHaveTextContent('Pflug');
    expect(rows[1]).toHaveTextContent('offen');
    expect(rows[2]).toHaveTextContent('Neues Mandat');
    expect(rows[2]).toHaveTextContent('Hof Neu');
    expect(rows[2]).toHaveTextContent('seit 3 Tagen nicht geändert');
    expect(rows[3]).toHaveTextContent('Mandat archiviert – nur löschen');
    expect(within(rowAt(rows, 3)).queryByRole('button', { name: 'Fortsetzen' })).toBeNull();
  });

  it('setzt einen Entwurf auf der Seite seines Formulars fort', async () => {
    stubServer({ 'GET /api/drafts': { status: 200, body: { drafts: DRAFTS } } });
    const router = renderPage();

    const rows = await screen.findAllByRole('row');
    await userEvent.click(within(rowAt(rows, 1)).getByRole('button', { name: 'Fortsetzen' }));

    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/mandate/MMMMMMMMMMMMMMMMMMMMMM');
    });
    expect(router.state.location.search).toBe('?entwurf=PPPPPPPPPPPPPPPPPPPPPP');
  });

  it('löscht nach Bestätigung genau einen Entwurf', async () => {
    const requests = stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: DRAFTS } },
      'DELETE /api/drafts/NNNNNNNNNNNNNNNNNNNNNN': { status: 204 },
    });
    renderPage();

    const rows = await screen.findAllByRole('row');
    await userEvent.click(within(rowAt(rows, 2)).getByRole('button', { name: 'Löschen' }));
    const dialog = screen.getByRole('alertdialog', { name: 'Entwurf löschen' });
    expect(dialog).toHaveTextContent('Die nicht gespeicherten Eingaben gehen verloren.');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Entwurf löschen' }));

    expect(await screen.findByText('Der Entwurf wurde gelöscht.')).toBeVisible();
    expect(screen.getAllByRole('row')).toHaveLength(3);
    expect(requests.map((r) => r.call)).toContain('DELETE /api/drafts/NNNNNNNNNNNNNNNNNNNNNN');
  });

  it('zeigt gescheitertes Löschen als Fehler, nicht als Erfolg (031 FR-009)', async () => {
    stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: DRAFTS } },
      'DELETE /api/drafts/NNNNNNNNNNNNNNNNNNNNNN': { status: 500, body: { status: 500 } },
    });
    renderPage();

    const rows = await screen.findAllByRole('row');
    await userEvent.click(within(rowAt(rows, 2)).getByRole('button', { name: 'Löschen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Entwurf löschen' }));

    const message = await screen.findByText(/konnte nicht gelöscht werden/);
    expect(message).toHaveClass('field-error');
    expect(message).not.toHaveClass('success');
    expect(screen.getAllByRole('row')).toHaveLength(4);
  });

  it('sagt, wenn es keine Entwürfe gibt', async () => {
    stubServer({ 'GET /api/drafts': { status: 200, body: { drafts: [] } } });
    renderPage();

    expect(await screen.findByText('Sie haben keine Entwürfe.')).toBeVisible();
  });
});
