/**
 * Tests of the own password in the initial setup (tasks.md T042, FR-006, FR-008).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { InitialPasswordPage } from './InitialPasswordPage';
import { passwordRejection } from './messages';

const SESSION = {
  'GET /api/auth/session': {
    status: 200,
    body: { step: 'PASSWORD_CHANGE', username: 'vertrauensperson.a' },
  },
};

describe('InitialPasswordPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('hat die Feldgrenzen und autocomplete-Werte für Passwortmanager', async () => {
    stubServer(SESSION);

    await renderPage(<InitialPasswordPage />, 'Eigenes Passwort festlegen');

    const password = screen.getByLabelText('Neues Passwort');
    expect(password).toHaveAttribute('autocomplete', 'new-password');
    expect(password).toHaveAttribute('minlength', '15');
    expect(password).toHaveAttribute('maxlength', '128');
    const hidden = document.querySelector('input[autocomplete="username"]');
    await waitFor(() => {
      expect(hidden).toHaveValue('vertrauensperson.a');
    });
  });

  it('kann das Passwort anzeigen', async () => {
    stubServer(SESSION);
    await renderPage(<InitialPasswordPage />, 'Eigenes Passwort festlegen');

    await userEvent.click(screen.getByLabelText('Passwort anzeigen'));

    expect(screen.getByLabelText('Neues Passwort')).toHaveAttribute('type', 'text');
  });

  it('zeigt den Grund einer Ablehnung', async () => {
    stubServer({
      ...SESSION,
      'POST /api/auth/initial-password': {
        status: 422,
        body: { status: 422, code: 'COMPROMISED' },
      },
    });
    await renderPage(<InitialPasswordPage />, 'Eigenes Passwort festlegen');

    await userEvent.click(screen.getByLabelText('Neues Passwort'));
    await userEvent.paste('ein ausreichend langes Passwort');
    await userEvent.click(screen.getByRole('button', { name: 'Passwort speichern' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(passwordRejection('COMPROMISED'));
  });

  it('ordnet die Ablehnung dem Feld zu (031 FR-009)', async () => {
    stubServer({
      ...SESSION,
      'POST /api/auth/initial-password': {
        status: 422,
        body: { status: 422, code: 'COMPROMISED' },
      },
    });
    await renderPage(<InitialPasswordPage />, 'Eigenes Passwort festlegen');
    const password = screen.getByLabelText('Neues Passwort');
    expect(password).not.toHaveAttribute('aria-invalid');
    expect(password).not.toHaveAttribute('aria-describedby');

    await userEvent.type(password, 'ein ausreichend langes Passwort');
    await userEvent.click(screen.getByRole('button', { name: 'Passwort speichern' }));

    await waitFor(() => {
      expect(password).toHaveAccessibleDescription(passwordRejection('COMPROMISED'));
    });
    expect(password).toBeInvalid();
  });

  it('kennt alle Ablehnungscodes des Vertrags', () => {
    for (const code of [
      'TOO_SHORT',
      'TOO_LONG',
      'CONTAINS_USERNAME',
      'CONTAINS_CONTEXT_WORD',
      'SAME_AS_START_PASSWORD',
      'COMPROMISED',
      'PASSWORD_CHECK_UNAVAILABLE',
    ]) {
      expect(passwordRejection(code)).not.toBe(passwordRejection('UNBEKANNT'));
    }
  });
});
