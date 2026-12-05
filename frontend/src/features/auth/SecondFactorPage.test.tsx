/**
 * Tests of the second factor (tasks.md T042, FR-001, contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import {
  ACCOUNT_LOCKED,
  LOGIN_FAILED,
  NO_PASSKEY_SUPPORT,
  PASSKEY_FAILED,
  RESET_PENDING,
} from './messages';
import { LoginPage } from './LoginPage';
import { normalizeRecoveryCode, SecondFactorPage } from './SecondFactorPage';
import * as webauthn from './webauthn';

const SESSION = { 'GET /api/auth/session': { status: 200, body: { step: 'SECOND_FACTOR' } } };

describe('SecondFactorPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('weist auf fehlende Passkey-Unterstützung hin', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(false);
    stubServer(SESSION);

    await renderPage(<SecondFactorPage />, 'Zweiter Faktor');

    expect(screen.getByRole('alert')).toHaveTextContent(NO_PASSKEY_SUPPORT);
    expect(screen.getByLabelText('Ersatzcode')).toHaveAttribute('autocomplete', 'one-time-code');
  });

  it('startet den Passkey erst nach dem Klick', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    const login = vi.spyOn(webauthn, 'loginWithPasskey').mockResolvedValue(undefined);
    stubServer(SESSION);
    await renderPage(<SecondFactorPage />, 'Zweiter Faktor');

    expect(login).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole('button', { name: 'Mit Passkey bestätigen' }));

    expect(login).toHaveBeenCalledOnce();
  });

  it('zeigt nach Abbruch einen Hinweis', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'loginWithPasskey').mockRejectedValue(
      new webauthn.PasskeyError('CANCELLED'),
    );
    stubServer(SESSION);
    await renderPage(<SecondFactorPage />, 'Zweiter Faktor');

    await userEvent.click(screen.getByRole('button', { name: 'Mit Passkey bestätigen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(PASSKEY_FAILED);
  });

  it('sendet den Ersatzcode ohne Gruppierung', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    const requests = stubServer({
      ...SESSION,
      'POST /api/auth/recovery-code': { status: 200, body: { step: 'AUTHENTICATED' } },
    });
    await renderPage(<SecondFactorPage />, 'Zweiter Faktor');

    await userEvent.type(screen.getByLabelText('Ersatzcode'), 'abcd efgh-ijkl mnop qrst uvwx yz');
    await userEvent.click(screen.getByRole('button', { name: 'Mit Ersatzcode anmelden' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/auth/recovery-code')?.body).toEqual({
        recoveryCode: 'ABCDEFGHIJKLMNOPQRSTUVWXYZ',
      });
    });
  });

  it('zeigt bei falschem Ersatzcode die neutrale Meldung', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    stubServer({
      ...SESSION,
      'POST /api/auth/recovery-code': { status: 401, body: { status: 401, code: 'LOGIN_FAILED' } },
    });
    await renderPage(<SecondFactorPage />, 'Zweiter Faktor');

    await userEvent.type(screen.getByLabelText('Ersatzcode'), 'falsch');
    await userEvent.click(screen.getByRole('button', { name: 'Mit Ersatzcode anmelden' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(LOGIN_FAILED);
  });

  it('nennt den Administrator in der neutralen Meldung (003 FR-020)', () => {
    expect(LOGIN_FAILED).toContain(
      'Wenn die Anmeldung wiederholt scheitert, wenden Sie sich an Ihren Administrator.',
    );
  });

  it('zeigt nach Passkey eines gesperrten Kontos den Grund auf der Anmeldeseite', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'loginWithPasskey').mockRejectedValue(
      new webauthn.PasskeyError('REJECTED', 'ACCOUNT_LOCKED'),
    );
    stubServer(SESSION);
    await renderPage(
      <>
        <SecondFactorPage />
        <LoginPage />
      </>,
      'Zweiter Faktor',
    );

    await userEvent.click(screen.getByRole('button', { name: 'Mit Passkey bestätigen' }));

    const alerts = await screen.findAllByRole('alert');
    expect(alerts.map((alert) => alert.textContent)).toEqual([ACCOUNT_LOCKED]);
  });

  it('zeigt nach Passkey bei ausstehendem Zurücksetzen den Hinweis mit Link', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'loginWithPasskey').mockRejectedValue(
      new webauthn.PasskeyError('REJECTED', 'RESET_PENDING'),
    );
    stubServer(SESSION);
    await renderPage(
      <>
        <SecondFactorPage />
        <LoginPage />
      </>,
      'Zweiter Faktor',
    );

    await userEvent.click(screen.getByRole('button', { name: 'Mit Passkey bestätigen' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(RESET_PENDING);
    expect(
      within(alert).getByRole('link', { name: 'Zugang mit Rücksetzcode neu einrichten' }),
    ).toHaveAttribute('href', '/zugang-zuruecksetzen');
  });

  it('zeigt nach Ersatzcode eines gesperrten Kontos den Grund ohne Vermerk', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    stubServer({
      ...SESSION,
      'POST /api/auth/recovery-code': {
        status: 403,
        body: { status: 403, code: 'ACCOUNT_LOCKED' },
      },
    });
    await renderPage(
      <>
        <SecondFactorPage />
        <LoginPage />
      </>,
      'Zweiter Faktor',
    );

    await userEvent.type(screen.getByLabelText('Ersatzcode'), 'ABCD');
    await userEvent.click(screen.getByRole('button', { name: 'Mit Ersatzcode anmelden' }));

    const alerts = await screen.findAllByRole('alert');
    expect(alerts.map((alert) => alert.textContent)).toEqual([ACCOUNT_LOCKED]);
  });

  it('normalisiert Ersatzcodes', () => {
    expect(normalizeRecoveryCode(' ab-cd ef ')).toBe('ABCDEF');
  });
});
