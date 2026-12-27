/**
 * Tests of the page of pending accounts (002 tasks.md T051; US3; FR-015, FR-016, FR-017;
 * contracts/ui.md: Verwaltung).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ApprovalsPage } from './ApprovalsPage';

/** A pending account. */
const PENDING = {
  id: 'konto-1',
  username: 'vp-abcdefgh',
  registeredAt: '2030-01-01T09:00:00Z',
  decisionDeadline: '2030-01-31T09:00:00Z',
  invitationNote: 'Bezirk Nord',
};

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @param pending the pending accounts
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null,
  pending: readonly unknown[] = [PENDING],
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
    'GET /api/admin/pending-accounts': { status: 200, body: pending },
  };
}

describe('ApprovalsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('listet ausstehende Konten mit Vermerk und Frist', async () => {
    stubServer(server(null));

    await renderPage(<ApprovalsPage />, 'Freigaben');

    const row = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    expect(within(row).getByText('Bezirk Nord')).toBeVisible();
    expect(within(row).getByText(/31\.01\.2030/)).toBeVisible();
  });

  it('zeigt bei leerer Liste einen Hinweis', async () => {
    stubServer(server(null, []));

    await renderPage(<ApprovalsPage />, 'Freigaben');

    expect(await screen.findByText('Keine Konten warten auf Freigabe.')).toBeVisible();
  });

  it('verlangt vor dem Freischalten die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<ApprovalsPage />, 'Freigaben');

    expect(await screen.findByRole('button', { name: 'Freischalten' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Ablehnen' })).toBeEnabled();
  });

  it('schaltet nach Nachfrage mit Benutzerkennung frei', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      [`POST /api/admin/pending-accounts/${PENDING.id}/approval`]: { status: 204 },
    });

    await renderPage(<ApprovalsPage />, 'Freigaben');
    await userEvent.click(await screen.findByRole('button', { name: 'Freischalten' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/vp-abcdefgh/)).toBeVisible();
    expect(within(dialog).getByText(/Benutzerkennung bei der Person/)).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Konto freischalten' })).toHaveClass(
      'primary',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Konto freischalten' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain(
        `POST /api/admin/pending-accounts/${PENDING.id}/approval`,
      );
    });
    expect(await screen.findByRole('status')).toHaveClass('success');
  });

  it('nennt beim Ablehnen die Endgültigkeit und meldet bereits Entschiedenes', async () => {
    stubServer({
      ...server(null),
      [`POST /api/admin/pending-accounts/${PENDING.id}/rejection`]: {
        status: 409,
        body: { status: 409, code: 'NOT_PENDING' },
      },
    });

    await renderPage(<ApprovalsPage />, 'Freigaben');
    await userEvent.click(await screen.findByRole('button', { name: 'Ablehnen' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/endgültig/)).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Konto ablehnen' })).toHaveClass('danger');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Konto ablehnen' }));

    const message = await screen.findByRole('status');
    expect(message).toHaveTextContent(/bereits entschieden/);
    expect(message).toHaveClass('failure');
  });

  it('behandelt eine abgelaufene erneute Anmeldung wie keine', async () => {
    stubServer(server('2000-01-01T00:00:00Z'));

    await renderPage(<ApprovalsPage />, 'Freigaben');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Freischalten' })).toBeDisabled();
  });
});
