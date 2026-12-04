/**
 * Tests of the page of accounts and roles (002 tasks.md T064; US6; FR-023; contracts/ui.md:
 * Verwaltung).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { AccountsPage } from './AccountsPage';

/** Accounts of the list. */
const ACCOUNTS = [
  { id: 'id-admin', username: 'admin.a', roles: ['ADMINISTRATOR'] },
  { id: 'id-vp', username: 'vp-abcdefgh', roles: ['TRUSTED_PERSON'] },
];

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the answers
 */
function server(reauthenticatedUntil: string | null): Record<string, StubAnswer> {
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
    'GET /api/admin/accounts': { status: 200, body: ACCOUNTS },
  };
}

describe('AccountsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('listet Konten mit Rollen; das eigene Konto ist nicht änderbar', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    const own = (await screen.findByText('admin.a')).closest('tr') as HTMLElement;
    expect(within(own).getByText('eigenes Konto')).toBeVisible();
    expect(within(own).queryByRole('button', { name: 'Rollen ändern' })).toBeNull();
    const other = screen.getByText('vp-abcdefgh').closest('tr') as HTMLElement;
    expect(within(other).getByRole('checkbox', { name: 'Vertrauensperson' })).toBeChecked();
    expect(within(other).getByRole('checkbox', { name: 'Administrator' })).not.toBeChecked();
  });

  it('verlangt die erneute Anmeldung vor Änderungen', async () => {
    stubServer(server(null));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    const other = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    expect(within(other).getByRole('button', { name: 'Rollen ändern' })).toBeDisabled();
  });

  it('ändert die Rollen nach Nachfrage', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'PUT /api/admin/accounts/id-vp/roles': { status: 204 },
    });

    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const other = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Administrator' }));
    await userEvent.click(within(other).getByRole('button', { name: 'Rollen ändern' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/vp-abcdefgh/)).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Rollen speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'PUT /api/admin/accounts/id-vp/roles')?.body).toEqual({
        roles: ['TRUSTED_PERSON', 'ADMINISTRATOR'],
      });
    });
  });

  it('erlaubt keine leere Rollenmenge', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const other = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Vertrauensperson' }));

    expect(within(other).getByRole('button', { name: 'Rollen ändern' })).toBeDisabled();
  });

  it('behandelt eine abgelaufene erneute Anmeldung wie keine', async () => {
    stubServer(server('2000-01-01T00:00:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    const other = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    expect(within(other).getByRole('button', { name: 'Rollen ändern' })).toBeDisabled();
  });
});
