/**
 * Tests of passkey registration and recovery codes in the initial setup (tasks.md T042, FR-005,
 * FR-007, contracts/ui.md).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { navigation } from '../../shared/api/client';
import { renderPage, stubServer } from '../../test/session';
import { NO_PASSKEY_SUPPORT } from './messages';
import { groupRecoveryCode, PasskeyEnrollmentPage } from './PasskeyEnrollmentPage';
import * as webauthn from './webauthn';

const CODES = Array.from({ length: 10 }, (_, i) => `ABCDEFGHIJKLMNOPQRSTUVWXY${String(i)}`);

const SERVER = {
  'GET /api/auth/session': { status: 200, body: { step: 'PASSKEY_ENROLLMENT' } },
  'POST /api/auth/recovery-codes': { status: 200, body: { recoveryCodes: CODES } },
  'POST /api/auth/recovery-codes/acknowledge': { status: 200, body: { step: 'AUTHENTICATED' } },
};

describe('PasskeyEnrollmentPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('weist auf fehlende Passkey-Unterstützung hin', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(false);
    stubServer(SERVER);

    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');

    expect(screen.getByRole('alert')).toHaveTextContent(NO_PASSKEY_SUPPORT);
  });

  it('zeigt nach der Registrierung die Codes gruppiert; „Weiter“ erst nach Bestätigung', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    const register = vi.spyOn(webauthn, 'registerPasskey').mockResolvedValue(undefined);
    const requests = stubServer(SERVER);
    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');

    await userEvent.clear(screen.getByLabelText('Name des Passkeys'));
    await userEvent.type(screen.getByLabelText('Name des Passkeys'), 'Laptop');
    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));

    await screen.findByRole('heading', { name: 'Ersatzcodes sichern' });
    expect(register).toHaveBeenCalledWith('Laptop');
    expect(screen.getAllByRole('listitem')).toHaveLength(10);
    expect(screen.getByText(groupRecoveryCode(CODES[0] ?? ''))).toBeVisible();
    const next = screen.getByRole('button', { name: 'Weiter' });
    expect(next).toBeDisabled();

    await userEvent.click(screen.getByLabelText('Ich habe die Ersatzcodes sicher aufbewahrt.'));
    expect(next).toBeEnabled();
    await userEvent.click(next);

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('POST /api/auth/recovery-codes/acknowledge');
    });
  });

  it('kopiert die Codes ohne Gruppierung', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'registerPasskey').mockResolvedValue(undefined);
    const writeText = vi.fn(() => Promise.resolve());
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    stubServer(SERVER);
    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');
    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));
    await screen.findByRole('heading', { name: 'Ersatzcodes sichern' });

    await userEvent.click(screen.getByRole('button', { name: 'Codes kopieren' }));

    expect(writeText).toHaveBeenCalledWith(CODES.join('\n'));
  });

  it('zeigt nach Abbruch der Registrierung einen Hinweis', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'registerPasskey').mockRejectedValue(new webauthn.PasskeyError('CANCELLED'));
    stubServer(SERVER);
    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');

    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));

    expect(await screen.findByRole('alert')).toBeVisible();
  });

  it('ruft nach fehlgeschlagenem Abruf nur die Codes erneut ab, ohne zweiten Passkey', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    const register = vi.spyOn(webauthn, 'registerPasskey').mockResolvedValue(undefined);
    stubServer({
      ...SERVER,
      'POST /api/auth/recovery-codes': { status: 503, body: { status: 503, code: 'UNAVAILABLE' } },
    });
    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');
    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Passkey ist registriert/);
    stubServer(SERVER);
    await userEvent.click(screen.getByRole('button', { name: 'Ersatzcodes abrufen' }));

    await screen.findByRole('heading', { name: 'Ersatzcodes sichern' });
    expect(register).toHaveBeenCalledOnce();
  });

  it('zeigt einen Hinweis, wenn die Bestätigung scheitert', async () => {
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'registerPasskey').mockResolvedValue(undefined);
    stubServer({
      ...SERVER,
      'POST /api/auth/recovery-codes/acknowledge': {
        status: 503,
        body: { status: 503, code: 'UNAVAILABLE' },
      },
    });
    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');
    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));
    await screen.findByRole('heading', { name: 'Ersatzcodes sichern' });
    await userEvent.click(screen.getByLabelText('Ich habe die Ersatzcodes sicher aufbewahrt.'));

    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/nicht abgeschlossen/);
    expect(screen.getByRole('button', { name: 'Weiter' })).toBeEnabled();
  });

  it('gruppiert Codes in Vierergruppen', () => {
    expect(groupRecoveryCode('ABCDEFGHIJ')).toBe('ABCD EFGH IJ');
  });

  it('leitet nur nach der Ersteinrichtung mit Code zu den Einladungscodes', async () => {
    const toFirstSetupDone = vi
      .spyOn(navigation, 'toFirstSetupDone')
      .mockImplementation(() => undefined);
    vi.spyOn(webauthn, 'supportsPasskeys').mockReturnValue(true);
    vi.spyOn(webauthn, 'registerPasskey').mockResolvedValue(undefined);
    stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: { step: 'PASSKEY_ENROLLMENT', username: 'admin.a', roles: [] },
      },
      'POST /api/auth/recovery-codes': { status: 200, body: { recoveryCodes: CODES } },
      'POST /api/auth/recovery-codes/acknowledge': {
        status: 200,
        body: { step: 'AUTHENTICATED', username: 'admin.a', roles: ['ADMINISTRATOR'] },
      },
    });

    await renderPage(<PasskeyEnrollmentPage />, 'Passkey registrieren');
    await userEvent.click(screen.getByRole('button', { name: 'Passkey registrieren' }));
    await userEvent.click(
      await screen.findByLabelText('Ich habe die Ersatzcodes sicher aufbewahrt.'),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    await waitFor(() => {
      expect(screen.queryByRole('alert')).toBeNull();
    });
    expect(toFirstSetupDone).not.toHaveBeenCalled();
  });
});
