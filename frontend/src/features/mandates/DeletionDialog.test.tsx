/**
 * Tests of the deletion as mistaken creation (tasks.md T100; FR-066, FR-072; contracts/ui.md).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { DeletionDialog } from './DeletionDialog';
import { MandateDetailPage } from './MandateDetailPage';

/** Path of the deletion. */
const DELETION = `POST /api/mandates/${MANDATE_ID}/deletion`;

/**
 * Renders the view of the test mandate.
 *
 * @returns the router
 */
function renderView(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      { path: '/mandate/:id', element: <MandateDetailPage /> },
      { path: '/mandate', element: <h1>Liste</h1> },
    ],
    { initialEntries: [`/mandate/${MANDATE_ID}`] },
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('DeletionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('bietet die Löschung nur bei deletableUntil', async () => {
    stubServer({ [`GET /api/mandates/${MANDATE_ID}`]: { status: 200, body: testMandate() } });

    renderView();

    expect(await screen.findByRole('button', { name: 'Kündigen' })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Als Fehlanlage löschen' })).toBeNull();
  });

  it('fragt mit Mandatsnummer, Versicherungsnehmer, Frist und Folgen nach und löscht erst dann', async () => {
    const requests = stubServer({
      [`GET /api/mandates/${MANDATE_ID}`]: {
        status: 200,
        body: testMandate({ deletableUntil: '2026-12-19T09:00:00Z' }),
      },
      [DELETION]: { status: 204 },
    });
    const router = renderView();

    await userEvent.click(await screen.findByRole('button', { name: 'Als Fehlanlage löschen' }));

    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('19.12.2026');
    expect(dialog).toHaveTextContent(
      /unwiderruflich entfernt, auch die Werte im Änderungsprotokoll/,
    );
    expect(dialog).toHaveTextContent(/Wiederherstellung ist nicht möglich/);
    expect(dialog).toHaveTextContent(/Mandatsnummer wird nicht neu vergeben/);
    expect(requests.filter((r) => r.call === DELETION)).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', { name: 'Endgültig löschen' }));

    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/mandate');
    });
    expect(requests.find((r) => r.call === DELETION)?.body).toEqual({
      version: 2,
      confirmed: true,
    });
  });

  it('ändert beim Abbrechen nichts', async () => {
    const cancel = vi.fn();
    const requests = stubServer({});
    render(
      <DeletionDialog
        mandate={testMandate({ deletableUntil: '2026-12-19T09:00:00Z' })}
        onDone={vi.fn()}
        onCancel={cancel}
        onProblem={vi.fn()}
      />,
    );

    await userEvent.keyboard('{Enter}');

    expect(cancel).toHaveBeenCalledOnce();
    expect(requests).toHaveLength(0);
  });

  it('meldet eine abgelaufene Frist', async () => {
    const problem = vi.fn();
    stubServer({
      [DELETION]: { status: 409, body: { status: 409, code: 'DELETION_PERIOD_EXPIRED' } },
    });
    render(
      <DeletionDialog
        mandate={testMandate({ deletableUntil: '2026-12-19T09:00:00Z' })}
        onDone={vi.fn()}
        onCancel={vi.fn()}
        onProblem={problem}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Endgültig löschen' }));

    await waitFor(() => {
      expect(problem).toHaveBeenCalledWith(
        'Die Frist für die Löschung als Fehlanlage ist abgelaufen.',
      );
    });
  });
});
