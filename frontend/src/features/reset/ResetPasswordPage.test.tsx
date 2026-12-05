/**
 * Tests of the password step of the reset (003 tasks.md T040; US2; FR-013; contracts/ui.md:
 * Zugang zurücksetzen).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../../shared/api/client';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ResetPasswordPage } from './ResetPasswordPage';

/** Session after redeeming a reset code. */
const SESSION: Record<string, StubAnswer> = {
  'GET /api/auth/session': {
    status: 200,
    body: {
      step: 'RESET_PASSWORD',
      username: 'vp-abcdefgh',
      roles: [],
      resetExpiresAt: '2099-01-01T10:00:00Z',
    },
  },
};

describe('ResetPasswordPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt Benutzerkennung, Restzeit und Hinweise', async () => {
    stubServer(SESSION);

    await renderPage(<ResetPasswordPage />, 'Neues Passwort festlegen');

    expect(screen.getByText('vp-abcdefgh', { selector: 'output' })).toBeVisible();
    expect(document.querySelector('input[autocomplete="username"]')).toHaveValue('vp-abcdefgh');
    expect(screen.getByLabelText('Neues Passwort')).toHaveAttribute('autocomplete', 'new-password');
    expect(screen.getByText(/Das Zurücksetzen muss bis .* abgeschlossen sein/)).toBeVisible();
    expect(screen.getByText(/Passwortmanager mit dem neuen Passwort/)).toBeVisible();
    expect(screen.getByText(/alten Passkeys werden mit dem Abschluss entfernt/)).toBeVisible();
  });

  it('nennt eine Ablehnung des Passworts', async () => {
    stubServer({
      ...SESSION,
      'POST /api/reset/password': { status: 422, body: { status: 422, code: 'COMPROMISED' } },
    });

    await renderPage(<ResetPasswordPage />, 'Neues Passwort festlegen');
    await userEvent.type(screen.getByLabelText('Neues Passwort'), 'ein bekanntes Passwort 123');
    await userEvent.click(screen.getByRole('button', { name: 'Passwort speichern' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Datenlecks/);
  });

  it('führt nach RESET_EXPIRED zurück zur Codeeingabe', async () => {
    stubServer({
      ...SESSION,
      'POST /api/reset/password': { status: 410, body: { status: 410, code: 'RESET_EXPIRED' } },
    });
    const toReset = vi.spyOn(navigation, 'toReset').mockImplementation(() => undefined);

    await renderPage(<ResetPasswordPage />, 'Neues Passwort festlegen');
    await userEvent.type(screen.getByLabelText('Neues Passwort'), 'ein neues langes Passwort');
    await userEvent.click(screen.getByRole('button', { name: 'Passwort speichern' }));

    await waitFor(() => {
      expect(toReset).toHaveBeenCalledWith(true);
    });
  });

  it('bricht ab und erklärt, dass der Code gilt und die alten Faktoren nicht', async () => {
    const requests = stubServer({ ...SESSION, 'DELETE /api/reset': { status: 204 } });
    const toReset = vi.spyOn(navigation, 'toReset').mockImplementation(() => undefined);

    await renderPage(<ResetPasswordPage />, 'Neues Passwort festlegen');
    expect(screen.getByText(/Rücksetzcode gilt dann bis zu seinem Ablauf weiter/)).toBeVisible();
    expect(screen.getByText(/bisherigen Faktoren funktionieren weiterhin nicht/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Zurücksetzen abbrechen' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('DELETE /api/reset');
    });
    await waitFor(() => {
      expect(toReset).toHaveBeenCalledWith(false);
    });
  });
});
