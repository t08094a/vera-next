/**
 * Tests of the page of the organisation (006 tasks.md T020, T036; US1, US3; contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { OrganisationPage } from './OrganisationPage';

/** The organisation as administrators see it. */
const ORGANISATION = {
  name: 'Testverein für Brandfälle',
  shortName: 'Testverein',
  accessContact: { label: 'Geschäftsstelle', email: 'zugang@example.org' },
  version: 3,
  createdAt: '2030-01-01T09:00:00Z',
  lastChangedAt: '2030-01-02T10:00:00Z',
  lastChangedBy: 'admin.b',
  reviewPending: false,
};

/** An entry of the change history. */
const CHANGE = {
  occurredAt: '2030-01-02T10:00:00Z',
  userName: 'admin.b',
  action: 'CHANGED',
  changes: [
    { field: 'SHORT_NAME', before: 'TV', after: 'Testverein' },
    { field: 'ACCESS_CONTACT_PHONE', before: '0911 1234', after: null },
    { field: 'LICENCE_NUMBER', before: null, after: 'AB 12' },
  ],
};

/**
 * Answers of the server.
 *
 * @param organisation the organisation, or null for none
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the answers
 */
function server(
  organisation: typeof ORGANISATION | null,
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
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
    'GET /api/admin/organisation':
      organisation === null ? { status: 204 } : { status: 200, body: organisation },
    'GET /api/admin/organisation/history': {
      status: 200,
      body: organisation === null ? [] : [CHANGE],
    },
  };
}

describe('OrganisationPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('legt die Organisation an und lässt leere Kontaktangaben weg', async () => {
    const answers = server(null);
    answers['POST /api/admin/organisation'] = { status: 201, body: ORGANISATION };
    const requests = stubServer(answers);

    await renderPage(<OrganisationPage />, 'Organisation');
    expect(await screen.findByText(/Es ist noch keine Organisation angelegt/)).toBeVisible();

    await userEvent.type(
      screen.getByLabelText('Name der Organisation'),
      ' Testverein für Brandfälle ',
    );
    await userEvent.type(screen.getByLabelText('Kurzname'), 'Testverein');
    await userEvent.type(screen.getByLabelText(/Bezeichnung/), 'Geschäftsstelle');
    await userEvent.type(screen.getByLabelText('E-Mail-Adresse'), 'zugang@example.org');
    answers['GET /api/admin/organisation'] = { status: 200, body: ORGANISATION };
    await userEvent.click(screen.getByRole('button', { name: 'Organisation anlegen' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Die Organisation wurde angelegt.');
    expect(screen.getByRole('status')).toHaveClass('success');
    const created = requests.find((r) => r.call === 'POST /api/admin/organisation');
    expect(created?.body).toEqual({
      name: 'Testverein für Brandfälle',
      shortName: 'Testverein',
      accessContact: { label: 'Geschäftsstelle', email: 'zugang@example.org' },
    });
    expect(await screen.findByRole('button', { name: 'Änderungen speichern' })).toBeVisible();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    stubServer(server(null, null));

    await renderPage(<OrganisationPage />, 'Organisation');

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Organisation anlegen' })).toBeDisabled();
  });

  it('zeigt Fehler je Feld ohne den Eingabewert', async () => {
    const answers = server(null);
    answers['POST /api/admin/organisation'] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [
          { field: 'shortName', code: 'TOO_LONG' },
          { field: 'accessContact', code: 'EMAIL_OR_PHONE_REQUIRED' },
        ],
      },
    };
    stubServer(answers);

    await renderPage(<OrganisationPage />, 'Organisation');
    await userEvent.type(await screen.findByLabelText('Name der Organisation'), 'Testverein');
    await userEvent.type(screen.getByLabelText('Kurzname'), 'TV');
    await userEvent.type(screen.getByLabelText(/Bezeichnung/), 'Büro');
    await userEvent.click(screen.getByRole('button', { name: 'Organisation anlegen' }));

    expect(await screen.findByText('Höchstens 30 Zeichen.')).toBeVisible();
    expect(screen.getByLabelText('Kurzname')).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByText('Bitte E-Mail-Adresse oder Telefonnummer angeben.')).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
    expect(screen.getByRole('status')).toHaveClass('failure');
  });

  it('zeigt letzte Änderung und Verlauf mit alten und neuen Werten', async () => {
    stubServer(server(ORGANISATION));

    await renderPage(<OrganisationPage />, 'Organisation');

    expect(
      await screen.findByText('Zuletzt geändert am 02.01.2030, 11:00 von admin.b.'),
    ).toBeVisible();
    expect(screen.getByLabelText('Name der Organisation')).toHaveValue('Testverein für Brandfälle');
    const row = (await screen.findByText('Geändert')).closest('tr');
    expect(row).not.toBeNull();
    const cells = within(row as HTMLElement);
    expect(cells.getByText(/Kurzname: vorher „TV“, jetzt „Testverein“/)).toBeVisible();
    expect(cells.getByText(/Kontakt: Telefon: vorher „0911 1234“, jetzt \(leer\)/)).toBeVisible();
    expect(cells.getByText(/Zulassungsnummer: vorher \(leer\), jetzt „AB 12“/)).toBeVisible();
  });

  it('sendet die gelesene Version und lädt bei STALE_VERSION neu', async () => {
    const answers = server(ORGANISATION);
    answers['PUT /api/admin/organisation'] = {
      status: 409,
      body: { status: 409, code: 'STALE_VERSION' },
    };
    const requests = stubServer(answers);

    await renderPage(<OrganisationPage />, 'Organisation');
    const shortName = await screen.findByLabelText('Kurzname');
    await waitFor(() => {
      expect(shortName).toHaveValue('Testverein');
    });
    await userEvent.clear(shortName);
    await userEvent.type(shortName, 'TVB');
    answers['GET /api/admin/organisation'] = {
      status: 200,
      body: { ...ORGANISATION, shortName: 'Neu', version: 4 },
    };
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Organisation wurde inzwischen geändert.',
    );
    const change = requests.find((r) => r.call === 'PUT /api/admin/organisation');
    expect(change?.body).toMatchObject({ shortName: 'TVB', version: 3 });
    await waitFor(() => {
      expect(screen.getByLabelText('Kurzname')).toHaveValue('Neu');
    });
  });

  it('bittet nach fremder Änderung um Prüfung und bestätigt sie (R-19)', async () => {
    const answers = server({ ...ORGANISATION, reviewPending: true });
    answers['POST /api/admin/organisation/review'] = { status: 204 };
    const requests = stubServer(answers);

    await renderPage(<OrganisationPage />, 'Organisation');
    const notice = await screen.findByRole('region', { name: 'Änderung prüfen' });
    expect(notice).toHaveTextContent('admin.b hat die Angaben am 02.01.2030, 11:00');
    answers['GET /api/admin/organisation'] = { status: 200, body: ORGANISATION };
    await userEvent.click(within(notice).getByRole('button', { name: 'Angaben geprüft' }));

    await waitFor(() => {
      expect(screen.queryByRole('region', { name: 'Änderung prüfen' })).toBeNull();
    });
    const confirmed = requests.find((r) => r.call === 'POST /api/admin/organisation/review');
    expect(confirmed?.body).toEqual({ version: 3 });
  });
});
