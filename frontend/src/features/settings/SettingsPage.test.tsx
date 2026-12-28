/**
 * Tests of the page „Einstellungen“ (spec 023 tasks.md T016; FR-001 to FR-012, contracts/ui.md).
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { GIVEN_PROFILES } from '../../test/outputProfiles';
import { stubServer, type StubAnswer } from '../../test/session';
import { groupedIban, SettingsPage } from './SettingsPage';
import { TrustedPersonProvider } from './TrustedPersonContext';

/** Path of the own details. */
const DETAILS = '/api/trusted-person/details';

/** The session of a logged in trusted person. */
const SESSION: StubAnswer = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

/** The profiles for printing and PDF; their section has its own tests (036). */
const PROFILES: StubAnswer = { status: 200, body: GIVEN_PROFILES };

/** Details without anything stored. */
const EMPTY = {
  name: null,
  phone: null,
  mobile: null,
  email: null,
  address: null,
  bankAccount: null,
  complete: false,
  version: 0,
  updatedAt: null,
};

/** Stored details with a bank account. */
const STORED = {
  ...EMPTY,
  name: 'Max Mustermann',
  phone: '09123 4567',
  bankAccount: { accountHolder: 'Max Mustermann', iban: 'DE02120300000000202051' },
  complete: true,
  version: 3,
  updatedAt: '2026-12-23T10:00:00Z',
};

/** An empty history. */
const NO_HISTORY: StubAnswer = { status: 200, body: { entries: [], more: false } };

/**
 * Renders the page with session and details context.
 */
async function renderSettings(): Promise<void> {
  render(
    <MemoryRouter>
      <SessionProvider>
        <TrustedPersonProvider>
          <SettingsPage />
        </TrustedPersonProvider>
      </SessionProvider>
    </MemoryRouter>,
  );
  await screen.findByRole('heading', { name: 'Einstellungen' });
}

describe('SettingsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die Profile zwischen Angaben und Verlauf (036 FR-001)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: EMPTY },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
    });
    await renderSettings();
    await screen.findByRole('heading', { name: 'Druckprofile' });

    expect(
      screen.getAllByRole('heading', { level: 2 }).map((heading) => heading.textContent),
    ).toEqual(['Meine Angaben', 'Druck- und PDF-Profile', 'Verlauf']);
  });

  it('meldet, wenn die Angaben nicht geladen werden konnten', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 500 },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
    });
    await renderSettings();

    expect(await screen.findByText('Die Angaben konnten nicht geladen werden.')).toHaveClass(
      'failure',
    );
  });

  it('markiert Name und Telefon als Pflicht und weist auf die Sperre hin (FR-002)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: EMPTY },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
    });
    await renderSettings();

    expect(await screen.findByLabelText('Name *')).toHaveAttribute('aria-required', 'true');
    expect(screen.getByLabelText('Telefon *')).toHaveAttribute('aria-required', 'true');
    expect(screen.getByLabelText('Mobil')).toHaveAttribute('aria-required', 'false');
    expect(screen.getByRole('note')).toHaveTextContent('keine Mandate anlegen');
    expect(screen.getByRole('note')).toHaveClass('warning');
    expect(screen.getByRole('button', { name: 'Speichern' })).toHaveClass('primary');
    expect(screen.getByText('Noch keine Änderungen.')).toBeVisible();
  });

  it('speichert die Angaben mit Version und bestätigt (FR-001)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: EMPTY },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
      [`PUT ${DETAILS}`]: {
        status: 200,
        body: { ...EMPTY, name: 'Max', phone: '0911 1', complete: true, version: 1 },
      },
    });
    await renderSettings();

    await userEvent.type(await screen.findByLabelText('Name *'), 'Max');
    await userEvent.type(screen.getByLabelText('Telefon *'), '0911 1');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Ihre Angaben sind gespeichert.');
    expect(screen.getByRole('status')).toHaveClass('success');
    const put = requests.find((r) => r.call === `PUT ${DETAILS}`);
    expect(put?.body).toMatchObject({ name: 'Max', phone: '0911 1', mobile: null, version: 0 });
  });

  it('zeigt Feldfehler am Feld und behält die Eingaben (FR-004)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: EMPTY },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
      [`PUT ${DETAILS}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'bankAccount.iban', code: 'INVALID_CHECKSUM' }],
        },
      },
    });
    await renderSettings();

    await userEvent.type(await screen.findByLabelText('IBAN'), 'DE02 1203 0000 0000 2020 52');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    const iban = screen.getByLabelText('IBAN');
    expect(await screen.findByText('Die Prüfziffer der IBAN stimmt nicht.')).toBeVisible();
    expect(iban).toHaveAttribute('aria-invalid', 'true');
    expect(iban).toHaveValue('DE02 1203 0000 0000 2020 52');
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
    expect(screen.getByRole('status')).toHaveClass('failure');
  });

  it('behält die Eingaben bei veraltetem Stand und bei Serverfehler (FR-010)', async () => {
    const answers: Record<string, StubAnswer> = {
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: STORED },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
      [`PUT ${DETAILS}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    };
    stubServer(answers);
    await renderSettings();

    const phone = await screen.findByLabelText('Telefon *');
    await userEvent.clear(phone);
    await userEvent.type(phone, '0911 2');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Angaben wurden inzwischen geändert. Bitte laden Sie die Seite neu.',
    );
    expect(phone).toHaveValue('0911 2');

    answers[`PUT ${DETAILS}`] = { status: 503, body: { status: 503, code: 'UNAVAILABLE' } };
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(await screen.findByText(/konnten nicht gespeichert werden/)).toBeVisible();
    expect(phone).toHaveValue('0911 2');
  });

  it('verlangt die erneute Anmeldung nur bei der Bankverbindung (FR-006)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: STORED },
      [`GET ${DETAILS}/history`]: NO_HISTORY,
      [`PUT ${DETAILS}`]: {
        status: 403,
        body: { status: 403, code: 'REAUTHENTICATION_REQUIRED' },
      },
    });
    await renderSettings();

    expect(await screen.findByLabelText('IBAN')).toHaveValue(groupedIban('DE02120300000000202051'));
    expect(screen.queryByText(/bitte erneut mit Passwort und Passkey anmelden/)).toBeNull();
    await userEvent.clear(screen.getByLabelText('IBAN'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(
      await screen.findByText(/Zum Ändern der Bankverbindung bitte erneut mit Passwort/),
    ).toBeVisible();
  });

  it('zeigt den Verlauf mit gekürzter IBAN und lädt ältere Einträge (FR-009, FR-011)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 200, body: STORED },
      [`GET ${DETAILS}/history`]: {
        status: 200,
        body: {
          entries: [
            {
              occurredAt: '2026-12-23T10:00:00Z',
              action: 'UPDATED',
              changes: [{ field: 'bankAccount.iban', old: null, new: 'DE…2051' }],
            },
          ],
          more: true,
        },
      },
      [`GET ${DETAILS}/history?before=2026-12-23T10%3A00%3A00Z`]: {
        status: 200,
        body: {
          entries: [
            {
              occurredAt: '2026-12-22T09:00:00Z',
              action: 'CREATED',
              changes: [{ field: 'phone', old: null, new: '09123 4567' }],
            },
          ],
          more: false,
        },
      },
    });
    await renderSettings();

    const table = await screen.findByRole('table');
    expect(within(table).getByText('DE…2051')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Ältere Einträge anzeigen' }));

    expect(await within(table).findByText('09123 4567')).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Ältere Einträge anzeigen' })).toBeNull();
    expect(requests.map((r) => r.call)).toContain(
      `GET ${DETAILS}/history?before=2026-12-23T10%3A00%3A00Z`,
    );
  });

  it('zeigt nicht lesbare Angaben ohne Formular (FR-011)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/output-profiles': PROFILES,
      [`GET ${DETAILS}`]: { status: 409, body: { status: 409, code: 'DETAILS_UNREADABLE' } },
      [`GET ${DETAILS}/history`]: {
        status: 409,
        body: { status: 409, code: 'DETAILS_UNREADABLE' },
      },
    });
    await renderSettings();

    expect(await screen.findByRole('alert')).toHaveTextContent('können nicht gelesen werden');
    expect(screen.queryByRole('button', { name: 'Speichern' })).toBeNull();
  });
});
