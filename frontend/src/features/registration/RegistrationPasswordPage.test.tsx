/**
 * Tests of the password step of the account creation (002 tasks.md T033; US2; FR-011, FR-012;
 * contracts/ui.md: Kontoanlage).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../../shared/api/client';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { RegistrationPasswordPage } from './RegistrationPasswordPage';

/** Session after redeeming a code. */
const SESSION: Record<string, StubAnswer> = {
  'GET /api/auth/session': {
    status: 200,
    body: {
      step: 'REGISTRATION_PASSWORD',
      username: 'vp-abcdefgh',
      roles: [],
      registrationExpiresAt: '2099-01-01T10:00:00Z',
    },
  },
};

describe('RegistrationPasswordPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt die vergebene Benutzerkennung und gibt sie dem Passwortmanager', async () => {
    stubServer(SESSION);

    await renderPage(<RegistrationPasswordPage />, 'Eigenes Passwort festlegen');

    expect(screen.getByText('vp-abcdefgh', { selector: 'output' })).toBeVisible();
    const hidden = document.querySelector('input[autocomplete="username"]');
    expect(hidden).toHaveValue('vp-abcdefgh');
    expect(screen.getByLabelText('Neues Passwort')).toHaveAttribute('autocomplete', 'new-password');
    expect(screen.getByText(/Die Kontoanlage muss bis/)).toBeVisible();
  });

  it('sendet das Passwort und nennt eine Ablehnung', async () => {
    const requests = stubServer({
      ...SESSION,
      'POST /api/registration/password': {
        status: 422,
        body: { status: 422, code: 'COMPROMISED' },
      },
    });

    await renderPage(<RegistrationPasswordPage />, 'Eigenes Passwort festlegen');
    await userEvent.type(screen.getByLabelText('Neues Passwort'), 'ein bekanntes Passwort 123');
    await userEvent.click(screen.getByRole('button', { name: 'Passwort speichern' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Datenlecks/);
    expect(requests.find((r) => r.call === 'POST /api/registration/password')?.body).toEqual({
      newPassword: 'ein bekanntes Passwort 123',
    });
  });

  it('bricht ab und erklärt, dass der Code gültig bleibt', async () => {
    const requests = stubServer({ ...SESSION, 'DELETE /api/registration': { status: 204 } });
    const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
    const toRegistration = vi
      .spyOn(navigation, 'toRegistration')
      .mockImplementation(() => undefined);

    await renderPage(<RegistrationPasswordPage />, 'Eigenes Passwort festlegen');
    expect(screen.getByText(/Ihr Code bleibt gültig/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Kontoanlage abbrechen' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('DELETE /api/registration');
    });
    expect(toLogin).not.toHaveBeenCalled();
    await waitFor(() => {
      expect(toRegistration).toHaveBeenCalledWith(false);
    });
  });
});
