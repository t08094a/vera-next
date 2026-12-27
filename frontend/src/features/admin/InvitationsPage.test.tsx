/**
 * Tests of the page of invitation codes (002 tasks.md T024; US1; FR-001, FR-003, FR-006;
 * contracts/ui.md: Verwaltung).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { InvitationsPage } from './InvitationsPage';

/** An open code of the list. */
const OPEN = {
  id: 'einladung-1',
  note: 'Bezirk Nord',
  createdAt: '2030-01-01T09:00:00Z',
  expiresAt: '2030-01-08T09:00:00Z',
  createdBy: 'admin.a',
};

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @param open the open codes
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null,
  open: readonly unknown[] = [OPEN],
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
    'GET /api/admin/invitations': { status: 200, body: open },
  };
}

describe('InvitationsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('listet offene Codes ohne Wert', async () => {
    stubServer(server(null));

    await renderPage(<InvitationsPage />, 'Einladungscodes');

    const row = (await screen.findByText('Bezirk Nord')).closest('tr');
    expect(row).not.toBeNull();
    expect(within(row as HTMLElement).getByText('admin.a')).toBeVisible();
    expect(screen.queryByText(/[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}/)).toBeNull();
  });

  it('zeigt bei leerer Liste einen Hinweis', async () => {
    stubServer(server(null, []));

    await renderPage(<InvitationsPage />, 'Einladungscodes');

    expect(await screen.findByText('Keine offenen Einladungscodes.')).toBeVisible();
  });

  it('verlangt vor dem Erzeugen die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<InvitationsPage />, 'Einladungscodes');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Neuen Code erzeugen' })).toBeDisabled();
  });

  it('zeigt den erzeugten Code genau einmal und vergisst ihn danach', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/invitations': {
        status: 201,
        body: { ...OPEN, id: 'neu', note: 'Bezirk Süd', code: 'K7QM-4XHT-9WRP' },
      },
    });
    const storage = vi.spyOn(Storage.prototype, 'setItem');

    await renderPage(<InvitationsPage />, 'Einladungscodes');
    await userEvent.type(screen.getByLabelText('Vermerk zur vorgesehenen Person'), 'Bezirk Süd');
    await userEvent.click(screen.getByRole('button', { name: 'Neuen Code erzeugen' }));

    expect(await screen.findByText('K7QM-4XHT-9WRP')).toBeVisible();
    expect(screen.getByText(/persönlich oder telefonisch/)).toBeVisible();
    expect(requests.find((r) => r.call === 'POST /api/admin/invitations')?.body).toEqual({
      note: 'Bezirk Süd',
    });
    expect(storage).not.toHaveBeenCalled();
    expect(window.location.href).not.toContain('K7QM');

    await userEvent.click(screen.getByRole('button', { name: 'Code übergeben, schließen' }));
    expect(screen.queryByText('K7QM-4XHT-9WRP')).toBeNull();
  });

  it('nennt die Grenze offener Codes', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/invitations': {
        status: 409,
        body: { status: 409, code: 'TOO_MANY_OPEN_INVITATIONS' },
      },
    });

    await renderPage(<InvitationsPage />, 'Einladungscodes');
    await userEvent.type(screen.getByLabelText('Vermerk zur vorgesehenen Person'), 'Bezirk Süd');
    await userEvent.click(screen.getByRole('button', { name: 'Neuen Code erzeugen' }));

    expect(await screen.findByText(/20 offene Codes/)).toBeVisible();
  });

  it('widerruft nach Nachfrage', async () => {
    const requests = stubServer({
      ...server(null),
      [`POST /api/admin/invitations/${OPEN.id}/revocation`]: { status: 204 },
    });

    await renderPage(<InvitationsPage />, 'Einladungscodes');
    await userEvent.click(await screen.findByRole('button', { name: 'Widerrufen' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/Bezirk Nord/)).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Code widerrufen' })).toHaveClass('primary');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Code widerrufen' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain(
        `POST /api/admin/invitations/${OPEN.id}/revocation`,
      );
    });
  });

  it('weist nach der Ersteinrichtung auf einen zweiten Administrator hin', async () => {
    stubServer(server(null));

    render(
      <MemoryRouter initialEntries={['/verwaltung/einladungen?ersteinrichtung=1']}>
        <SessionProvider>
          <InvitationsPage />
        </SessionProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText(/zweiten Administrator/)).toBeVisible();
  });

  it('behandelt eine abgelaufene erneute Anmeldung wie keine', async () => {
    stubServer(server('2000-01-01T00:00:00Z'));

    await renderPage(<InvitationsPage />, 'Einladungscodes');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Neuen Code erzeugen' })).toBeDisabled();
  });

  it('sperrt das Erzeugen ohne Organisation und verweist auf ihre Anlage (006 FR-004)', async () => {
    stubServer({
      ...server('2099-01-01T00:00:00Z'),
      'GET /api/organisation': { status: 204 },
    });

    await renderPage(<InvitationsPage />, 'Einladungscodes', true);

    expect(await screen.findByRole('link', { name: 'Organisation anlegen' })).toHaveAttribute(
      'href',
      '/verwaltung/organisation',
    );
    expect(screen.getByRole('button', { name: 'Neuen Code erzeugen' })).toBeDisabled();
  });

  it('zeigt den Hinweis, wenn der Server ORGANISATION_MISSING meldet', async () => {
    stubServer({
      ...server('2099-01-01T00:00:00Z'),
      'POST /api/admin/invitations': {
        status: 409,
        body: { status: 409, code: 'ORGANISATION_MISSING' },
      },
    });

    await renderPage(<InvitationsPage />, 'Einladungscodes');
    await userEvent.type(screen.getByLabelText('Vermerk zur vorgesehenen Person'), 'Bezirk Süd');
    await userEvent.click(screen.getByRole('button', { name: 'Neuen Code erzeugen' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Zuerst die Organisation anlegen');
    expect(screen.getByRole('status')).toHaveClass('failure');
  });
});
