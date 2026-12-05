/**
 * Tests of the account page (tasks.md T094; US6; FR-049 to FR-052; contracts/ui.md).
 */
import { fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { AccountPage } from './AccountPage';
import * as webauthn from './webauthn';

/** A passkey of the list. */
const PASSKEY = {
  credentialId: 'cred-1',
  label: 'Laptop',
  createdAt: '2026-11-01T09:00:00Z',
  lastUsedAt: null,
};

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @param passkeys the passkeys
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null,
  passkeys: readonly unknown[] = [PASSKEY],
): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', reauthenticatedUntil },
    },
    'GET /api/account/passkeys': { status: 200, body: passkeys },
    'GET /api/account/sessions': {
      status: 200,
      body: [
        {
          sessionRef: 'AAAAAAAAAAAAAAAAAAAAAA',
          createdAt: '2026-11-29T08:00:00Z',
          lastAccessAt: '2026-11-29T09:00:00Z',
          current: true,
        },
        {
          sessionRef: 'BBBBBBBBBBBBBBBBBBBBBB',
          createdAt: '2026-11-28T08:00:00Z',
          lastAccessAt: '2026-11-28T09:00:00Z',
          userAgent: 'Firefox',
          current: false,
        },
      ],
    },
  };
}

describe('AccountPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('verlangt vor Änderungen die erneute Anmeldung', async () => {
    stubServer(server(null));

    await renderPage(<AccountPage />, 'Zugang verwalten');

    expect(screen.getByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Passwort ändern' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Neue Ersatzcodes erzeugen' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Passkey hinzufügen' })).toBeDisabled();
  });

  it('behandelt eine abgelaufene erneute Anmeldung wie keine (Review 2026-12-04)', async () => {
    stubServer(server('2000-01-01T00:00:00Z'));

    await renderPage(<AccountPage />, 'Zugang verwalten');

    expect(screen.getByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Passwort ändern' })).toBeDisabled();
  });

  it('führt die erneute Anmeldung mit Passwort und Passkey durch', async () => {
    vi.spyOn(webauthn, 'loginWithPasskey').mockResolvedValue(undefined);
    const requests = stubServer({
      ...server(null),
      'POST /api/account/reauthentication': {
        status: 200,
        body: { step: 'AUTHENTICATED' },
      },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');

    fireEvent.change(screen.getByLabelText('Passwort'), { target: { value: 'mein Passwort' } });
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Mit Passkey bestätigen' }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Passwort ändern' })).toBeEnabled();
    });
    expect(requests.find((r) => r.call === 'POST /api/account/reauthentication')?.body).toEqual({
      password: 'mein Passwort',
    });
  });

  it('bietet für den letzten Passkey kein Entfernen', async () => {
    stubServer(server('2099-01-01T09:05:00Z'));

    await renderPage(<AccountPage />, 'Zugang verwalten');

    expect(await screen.findByText('Laptop')).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Entfernen' })).toBeNull();
    expect(screen.getByText('Der letzte Passkey kann nicht entfernt werden.')).toBeVisible();
  });

  it('bietet nach dem Passwortwechsel „Andere Sitzungen beenden“ an', async () => {
    const requests = stubServer({
      ...server('2099-01-01T09:05:00Z', [
        PASSKEY,
        { ...PASSKEY, credentialId: 'cred-2', label: 'Handy' },
      ]),
      'PUT /api/account/password': { status: 204 },
      'POST /api/account/sessions/terminate-others': { status: 204 },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');
    expect(await screen.findAllByRole('button', { name: 'Entfernen' })).toHaveLength(2);

    fireEvent.change(screen.getByLabelText('Aktuelles Passwort'), { target: { value: 'alt' } });
    fireEvent.change(screen.getByLabelText('Neues Passwort'), {
      target: { value: 'ein neues langes Passwort' },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Passwort ändern' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Andere Sitzungen beenden' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('POST /api/account/sessions/terminate-others');
    });
    expect(await screen.findByText('Alle anderen Sitzungen wurden beendet.')).toBeVisible();
  });

  it('zeigt Sitzungen und fordert beim Beenden ohne Bestätigung zur Anmeldung auf', async () => {
    stubServer({
      ...server(null),
      'DELETE /api/account/sessions/BBBBBBBBBBBBBBBBBBBBBB': {
        status: 403,
        body: { status: 403, code: 'REAUTHENTICATION_REQUIRED' },
      },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');
    expect(await screen.findByText(/Diese Sitzung/)).toBeVisible();
    expect(screen.getByText(/Firefox/)).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Beenden' }));

    expect(await screen.findByText(/Bitte melden Sie sich zuerst erneut an/)).toBeVisible();
  });

  it('zeigt neue Ersatzcodes einmal an', async () => {
    stubServer({
      ...server('2099-01-01T09:05:00Z'),
      'POST /api/account/recovery-codes': {
        status: 200,
        body: {
          recoveryCodes: Array.from(
            { length: 10 },
            (_, i) => `ABCDEFGHIJKLMNOPQRSTUVWXY${String(i)}`,
          ),
        },
      },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');

    await userEvent.click(screen.getByRole('button', { name: 'Neue Ersatzcodes erzeugen' }));

    expect(await screen.findByText('ABCD EFGH IJKL MNOP QRST UVWX Y0')).toBeVisible();
    expect(screen.getByText(/nur jetzt angezeigt/)).toBeVisible();
  });

  it('zeigt den Verlauf des Zugangs ohne Vermerk und Administrator (003 FR-020)', async () => {
    stubServer({
      ...server(null),
      'GET /api/account/access-history': {
        status: 200,
        body: {
          lastResetAt: '2026-11-20T10:00:00Z',
          lastLock: { lockedAt: '2026-11-25T08:00:00Z', unlockedAt: '2026-11-26T09:30:00Z' },
        },
      },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');

    const history = await screen.findByRole('region', { name: 'Verlauf Ihres Zugangs' });
    expect(history).toHaveTextContent('Letzte Neueinrichtung: 20.11.2026, 11:00');
    expect(history).toHaveTextContent(
      'Letzter Sperrzeitraum: 25.11.2026, 09:00 bis 26.11.2026, 10:30',
    );
  });

  it('zeigt einen leeren Verlauf als „keine“', async () => {
    stubServer({
      ...server(null),
      'GET /api/account/access-history': {
        status: 200,
        body: { lastResetAt: null, lastLock: null },
      },
    });
    await renderPage(<AccountPage />, 'Zugang verwalten');

    const history = await screen.findByRole('region', { name: 'Verlauf Ihres Zugangs' });
    expect(history).toHaveTextContent('Letzte Neueinrichtung: keine');
    expect(history).toHaveTextContent('Letzter Sperrzeitraum: keiner');
  });
});
