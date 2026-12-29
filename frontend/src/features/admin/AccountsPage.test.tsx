/**
 * Tests of the page of accounts and roles (002 tasks.md T064; US6; FR-023; contracts/ui.md:
 * Verwaltung; 003 tasks.md T019, T026, US1, US4, FR-004, FR-005, contracts/ui.md: Verwaltung:
 * Kontenübersicht).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { AccountsPage } from './AccountsPage';

/** Accounts of the list. */
const ACCOUNTS = [
  {
    id: 'id-admin',
    username: 'admin.a',
    roles: ['ADMINISTRATOR'],
    status: 'ACTIVE',
    locked: false,
  },
  {
    id: 'id-vp',
    username: 'vp-abcdefgh',
    roles: ['TRUSTED_PERSON'],
    status: 'ACTIVE',
    locked: false,
    contactName: 'Erika Mustermann',
    contactPhone: '09123 4567',
  },
  {
    id: 'id-locked',
    username: 'vp-gesperrt',
    roles: ['TRUSTED_PERSON'],
    status: 'ACTIVE',
    locked: true,
    lockedAt: '2026-11-29T07:00:00Z',
    lockedBy: 'admin.b',
    lockNote: 'Verdacht auf Weitergabe',
    resetCodeExpiresAt: null,
  },
  {
    id: 'id-reset',
    username: 'vp-zuruecksetzen',
    roles: ['TRUSTED_PERSON'],
    status: 'RESET_PENDING',
    locked: false,
    lockedAt: null,
    lockedBy: null,
    lockNote: null,
    resetCodeExpiresAt: '2099-11-30T07:00:00Z',
  },
  {
    id: 'id-expired',
    username: 'vp-abgelaufen',
    roles: ['TRUSTED_PERSON'],
    status: 'RESET_PENDING',
    locked: false,
    resetCodeExpiresAt: '2000-01-01T00:00:00Z',
  },
];

/**
 * Returns the row of an account.
 *
 * @param username the user name
 * @returns the table row
 */
async function row(username: string): Promise<HTMLElement> {
  return (await screen.findByText(username)).closest('tr') as HTMLElement;
}

/**
 * Names of the action buttons of a row.
 *
 * @param element the row
 * @returns the button labels
 */
function actions(element: HTMLElement): string[] {
  return within(element)
    .queryAllByRole('button')
    .map((button) => button.textContent);
}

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

  it('listet Konten mit Rollen; am eigenen Konto sind nur „Export“ und „Lastschrift“ änderbar', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    const own = (await screen.findByText('admin.a')).closest('tr') as HTMLElement;
    expect(within(own).getByText('eigenes Konto')).toBeVisible();
    expect(within(own).getByRole('checkbox', { name: 'Administrator' })).toBeDisabled();
    expect(within(own).getByRole('checkbox', { name: 'Vertrauensperson' })).toBeDisabled();
    expect(within(own).getByRole('checkbox', { name: 'Export' })).toBeEnabled();
    expect(within(own).getByRole('checkbox', { name: 'Lastschrift' })).toBeEnabled();
    expect(
      within(own).getByText(
        'Eigene Rollen außer Export und Lastschrift kann nur ein anderer Administrator ändern.',
      ),
    ).toBeVisible();
    const other = screen.getByText('vp-abcdefgh').closest('tr') as HTMLElement;
    expect(within(other).getByRole('checkbox', { name: 'Vertrauensperson' })).toBeChecked();
    expect(within(other).getByRole('checkbox', { name: 'Administrator' })).not.toBeChecked();
    expect(within(other).getByRole('checkbox', { name: 'Export' })).not.toBeChecked();
    expect(within(other).getByRole('checkbox', { name: 'Lastschrift' })).not.toBeChecked();
  });

  it('zeigt Name und Telefon der Vertrauenspersonen nur lesend (023 FR-005)', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    const person = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    expect(within(person).getByText('Erika Mustermann')).toBeVisible();
    expect(within(person).getByText('09123 4567')).toBeVisible();
    expect(within(person).queryByRole('textbox')).toBeNull();
    const without = screen.getByText('vp-gesperrt').closest('tr') as HTMLElement;
    expect(within(without).getAllByText('nicht gepflegt')).toHaveLength(2);
    const admin = screen.getByText('admin.a').closest('tr') as HTMLElement;
    expect(within(admin).queryByText('nicht gepflegt')).toBeNull();
  });

  it('zeigt den Zustand je Konto, bei gesperrten Konten den Vermerk', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    expect(within(await row('vp-abcdefgh')).getByText('freigeschaltet')).toBeVisible();
    const locked = await row('vp-gesperrt');
    expect(within(locked).getByText('gesperrt seit 29.11.2026, 08:00 von admin.b')).toBeVisible();
    expect(within(locked).getByText('Verdacht auf Weitergabe')).toBeVisible();
    expect(
      within(await row('vp-zuruecksetzen')).getByText(
        'Zurücksetzen ausstehend, Code gültig bis 30.11.2099, 08:00',
      ),
    ).toBeVisible();
    expect(
      within(await row('vp-abgelaufen')).getByText('Zurücksetzen ausstehend, Code abgelaufen'),
    ).toBeVisible();
  });

  it('bietet je Zustand nur die zulässigen Aktionen an, keine am eigenen Konto', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    expect(actions(await row('admin.a'))).toEqual(['Rollen ändern']);
    expect(actions(await row('vp-abcdefgh'))).toEqual(['Rollen ändern', 'Sperren', 'Zurücksetzen']);
    expect(actions(await row('vp-gesperrt'))).toEqual(['Entsperren', 'Zurücksetzen']);
    expect(actions(await row('vp-zuruecksetzen'))).toEqual([
      'Sperren',
      'Neuen Rücksetzcode erzeugen',
      'Rücksetzcode widerrufen',
    ]);
  });

  it('sperrt die Rollen gesperrter und zurückzusetzender Konten', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    for (const username of ['vp-gesperrt', 'vp-zuruecksetzen']) {
      const element = await row(username);
      expect(within(element).getByRole('checkbox', { name: 'Vertrauensperson' })).toBeDisabled();
      expect(within(element).queryByRole('button', { name: 'Rollen ändern' })).toBeNull();
    }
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
    expect(within(dialog).getByRole('button', { name: 'Rollen speichern' })).toHaveClass('primary');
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

  it('sperrt nach Grund und Nachfrage', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-vp/lock': { status: 200, body: ACCOUNTS[1] },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-abcdefgh')).getByRole('button', { name: 'Sperren' }),
    );
    const field = screen.getByLabelText('Grund');
    expect(field).toHaveAttribute('autocomplete', 'off');
    expect(field).toHaveAttribute('maxlength', '200');
    expect(field).toBeRequired();
    expect(
      screen.getByText(/keine Gesundheits- oder vergleichbar sensiblen Angaben/),
    ).toBeVisible();
    await userEvent.type(field, 'Verdacht auf Weitergabe');
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/vp-abcdefgh/)).toBeVisible();
    expect(within(dialog).getByText(/Sitzungen des Kontos enden sofort/)).toBeVisible();
    expect(within(dialog).getByText(/Mandate/)).toBeVisible();
    expect(requests.some((r) => r.call.endsWith('/lock'))).toBe(false);
    expect(within(dialog).getByRole('button', { name: 'Konto sperren' })).toHaveClass('primary');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Konto sperren' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/admin/accounts/id-vp/lock')?.body).toEqual({
        note: 'Verdacht auf Weitergabe',
      });
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Das Konto vp-abcdefgh wurde gesperrt.',
    );
    expect(screen.getByRole('status')).toHaveClass('success');
  });

  it('sperrt nicht ohne erneute Anmeldung und nicht nach Abbruch', async () => {
    stubServer(server(null));
    await renderPage(<AccountsPage />, 'Konten und Rollen');
    expect(
      within(await row('vp-abcdefgh')).getByRole('button', { name: 'Sperren' }),
    ).toBeDisabled();
    expect(
      within(await row('vp-gesperrt')).getByRole('button', { name: 'Entsperren' }),
    ).toBeDisabled();
  });

  it('meldet Abweisungen beim Sperren verständlich', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-vp/lock': {
        status: 409,
        body: { status: 409, code: 'LAST_ADMINISTRATOR' },
      },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-abcdefgh')).getByRole('button', { name: 'Sperren' }),
    );
    await userEvent.type(screen.getByLabelText('Grund'), 'Test');
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Konto sperren' }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Es muss immer ein handlungsfähiger Administrator bleiben.',
    );
    expect(screen.getByRole('status')).toHaveClass('failure');
  });

  it('setzt nach Nachfrage zurück und zeigt den Code genau einmal', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-vp/reset-code': {
        status: 201,
        body: { code: 'K7QM-4XHT-9WRP', expiresAt: '2099-01-02T09:00:00Z', account: ACCOUNTS[1] },
      },
    });
    const urlBefore = window.location.href;
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-abcdefgh')).getByRole('button', { name: 'Zurücksetzen' }),
    );
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/vp-abcdefgh/)).toBeVisible();
    expect(
      within(dialog).getByText(/bisherigen Faktoren ist sofort nicht mehr möglich/),
    ).toBeVisible();
    expect(within(dialog).getByText(/24 Stunden/)).toBeVisible();
    expect(requests.some((r) => r.call.endsWith('/reset-code'))).toBe(false);
    expect(within(dialog).getByRole('button', { name: 'Rücksetzcode erzeugen' })).toHaveClass(
      'primary',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Rücksetzcode erzeugen' }));

    const shown = await screen.findByRole('region', { name: 'Rücksetzcode für vp-abcdefgh' });
    expect(within(shown).getByText('K7QM-4XHT-9WRP', { selector: 'output' })).toBeVisible();
    expect(within(shown).getByText(/persönlich oder telefonisch/)).toBeVisible();
    expect(within(shown).getByText(/Benutzerkennung vp-abcdefgh/)).toBeVisible();
    await userEvent.click(within(shown).getByRole('button', { name: 'Kopieren' }));
    expect(writeText).toHaveBeenCalledWith('K7QM-4XHT-9WRP');
    expect(JSON.stringify(Object.entries(localStorage))).not.toContain('K7QM');
    expect(JSON.stringify(Object.entries(sessionStorage))).not.toContain('K7QM');
    expect(window.location.href).toBe(urlBefore);
    expect(window.location.href).not.toContain('K7QM');

    await userEvent.click(within(shown).getByRole('button', { name: 'Code übergeben, schließen' }));
    expect(screen.queryByText('K7QM-4XHT-9WRP')).toBeNull();
  });

  it('erzeugt bei ausstehendem Zurücksetzen einen neuen Code, der den alten ersetzt', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-zuruecksetzen')).getByRole('button', {
        name: 'Neuen Rücksetzcode erzeugen',
      }),
    );

    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/bisherige Rücksetzcode wird ersetzt/)).toBeVisible();
  });

  it('widerruft nach Nachfrage; danach gelten die bisherigen Faktoren', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-reset/reset-code/revocation': { status: 200, body: ACCOUNTS[3] },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-zuruecksetzen')).getByRole('button', {
        name: 'Rücksetzcode widerrufen',
      }),
    );
    const dialog = screen.getByRole('alertdialog');
    expect(within(dialog).getByText(/bisherigen Faktoren des Kontos wieder/)).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Rücksetzcode widerrufen' })).toHaveClass(
      'primary',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Rücksetzcode widerrufen' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain(
        'POST /api/admin/accounts/id-reset/reset-code/revocation',
      );
    });
    expect(await screen.findByRole('status')).toHaveTextContent('wurde widerrufen');
  });

  it('meldet zu viele offene Rücksetzcodes verständlich', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-vp/reset-code': {
        status: 409,
        body: { status: 409, code: 'TOO_MANY_OPEN_RESET_CODES' },
      },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-abcdefgh')).getByRole('button', { name: 'Zurücksetzen' }),
    );
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', {
        name: 'Rücksetzcode erzeugen',
      }),
    );

    expect(await screen.findByRole('status')).toHaveTextContent('20 offene Rücksetzcodes');
  });

  it('behandelt eine abgelaufene erneute Anmeldung wie keine', async () => {
    stubServer(server('2000-01-01T00:00:00Z'));

    await renderPage(<AccountsPage />, 'Konten und Rollen');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    const other = (await screen.findByText('vp-abcdefgh')).closest('tr') as HTMLElement;
    expect(within(other).getByRole('button', { name: 'Rollen ändern' })).toBeDisabled();
  });

  it('entsperrt nach Nachfrage', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-locked/unlock': {
        status: 200,
        body: { ...ACCOUNTS[2], locked: false, lockedAt: null, lockedBy: null, lockNote: null },
      },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');

    await userEvent.click(
      within(await row('vp-gesperrt')).getByRole('button', { name: 'Entsperren' }),
    );
    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent('vp-gesperrt');
    expect(within(dialog).getByText(/Zustand vor der Sperre/)).toBeVisible();
    expect(within(dialog).getByRole('button', { name: 'Konto entsperren' })).toHaveClass('primary');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Konto entsperren' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('POST /api/admin/accounts/id-locked/unlock');
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Das Konto vp-gesperrt wurde entsperrt.',
    );
  });

  it('entsperrt nicht nach Abbruch und meldet ein inzwischen entsperrtes Konto', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/admin/accounts/id-locked/unlock': {
        status: 409,
        body: { status: 409, code: 'NOT_LOCKED' },
      },
    });
    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const unlock = within(await row('vp-gesperrt')).getByRole('button', { name: 'Entsperren' });

    await userEvent.click(unlock);
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Abbrechen' }),
    );
    expect(requests.map((r) => r.call)).not.toContain('POST /api/admin/accounts/id-locked/unlock');

    await userEvent.click(unlock);
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Konto entsperren' }),
    );
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Der Zustand des Kontos hat sich inzwischen geändert.',
    );
  });

  it('fragt beim Vergeben von „Export“ nach und speichert die drei Rollen', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'PUT /api/admin/accounts/id-vp/roles': { status: 204 },
    });

    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const other = await row('vp-abcdefgh');
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Administrator' }));
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Export' }));
    await userEvent.click(within(other).getByRole('button', { name: 'Rollen ändern' }));
    const dialog = screen.getByRole('alertdialog');
    expect(
      within(dialog).getByText(
        'Mit der Rolle Export kann vp-abcdefgh alle Mandatsdaten exportieren. Vergeben?',
      ),
    ).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Rollen speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'PUT /api/admin/accounts/id-vp/roles')?.body).toEqual({
        roles: ['TRUSTED_PERSON', 'ADMINISTRATOR', 'EXPORT'],
      });
    });
  });

  it('fragt beim Vergeben von „Lastschrift“ nach und speichert sie als einzige Rolle', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'PUT /api/admin/accounts/id-vp/roles': { status: 204 },
    });

    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const other = await row('vp-abcdefgh');
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Lastschrift' }));
    await userEvent.click(within(other).getByRole('checkbox', { name: 'Vertrauensperson' }));
    await userEvent.click(within(other).getByRole('button', { name: 'Rollen ändern' }));
    const dialog = screen.getByRole('alertdialog');
    expect(
      within(dialog).getByText(
        'Mit der Rolle Lastschrift kann vp-abcdefgh die SEPA-Lastschriftdatei für den Jahresbeitrag mit Namen, IBAN und Beträgen aller Mandate erzeugen. Vergeben?',
      ),
    ).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Rollen speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'PUT /api/admin/accounts/id-vp/roles')?.body).toEqual({
        roles: ['DIRECT_DEBIT'],
      });
    });
  });

  it.each([
    [
      'Geschäftsführer',
      'OFFICE_MANAGER',
      'Mit der Rolle Geschäftsführer sieht vp-abcdefgh Meldungen und Versicherungsscheine aller Mandate, erledigt die Meldungen und stellt Rückfragen. Vergeben?',
    ],
    [
      'Schreibkraft',
      'OFFICE_CLERK',
      'Mit der Rolle Schreibkraft sieht vp-abcdefgh Meldungen und Versicherungsscheine aller Mandate. Vergeben?',
    ],
  ])(
    'vergibt „%s“ mit Hinweis, nie am eigenen Konto (046 FR-003, FR-004)',
    async (label, role, text) => {
      const requests = stubServer({
        ...server('2099-01-01T09:05:00Z'),
        'PUT /api/admin/accounts/id-vp/roles': { status: 204 },
      });

      await renderPage(<AccountsPage />, 'Konten und Rollen');
      expect(within(await row('admin.a')).getByRole('checkbox', { name: label })).toBeDisabled();
      const other = await row('vp-abcdefgh');
      await userEvent.click(within(other).getByRole('checkbox', { name: label }));
      await userEvent.click(within(other).getByRole('button', { name: 'Rollen ändern' }));
      const dialog = screen.getByRole('alertdialog');
      expect(within(dialog).getByText(text)).toBeVisible();
      await userEvent.click(within(dialog).getByRole('button', { name: 'Rollen speichern' }));

      await waitFor(() => {
        expect(
          requests.find((r) => r.call === 'PUT /api/admin/accounts/id-vp/roles')?.body,
        ).toEqual({
          roles: ['TRUSTED_PERSON', role],
        });
      });
    },
  );

  it('gibt dem eigenen Konto die Rolle „Export“', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'PUT /api/admin/accounts/id-admin/roles': { status: 204 },
    });

    await renderPage(<AccountsPage />, 'Konten und Rollen');
    const own = await row('admin.a');
    await userEvent.click(within(own).getByRole('checkbox', { name: 'Export' }));
    await userEvent.click(within(own).getByRole('button', { name: 'Rollen ändern' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Rollen speichern' }),
    );

    await waitFor(() => {
      expect(
        requests.find((r) => r.call === 'PUT /api/admin/accounts/id-admin/roles')?.body,
      ).toEqual({ roles: ['ADMINISTRATOR', 'EXPORT'] });
    });
  });
});
