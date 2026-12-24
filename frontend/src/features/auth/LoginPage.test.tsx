/**
 * Tests of the login page (tasks.md T042, FR-002, FR-008, contracts/ui.md).
 */
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { SessionProvider } from '../../app/SessionContext';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { LoginPage } from './LoginPage';
import { LOGIN_FAILED } from './messages';

describe('LoginPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('ist ein echtes Formular für Passwortmanager', async () => {
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } } });

    await renderPage(<LoginPage />, 'Anmelden');

    const username = screen.getByLabelText('Benutzerkennung');
    const password = screen.getByLabelText('Passwort');
    expect(username).toHaveAttribute('autocomplete', 'username');
    expect(password).toHaveAttribute('autocomplete', 'current-password');
    expect(password).toHaveAttribute('type', 'password');
    expect(password).toHaveAttribute('maxlength', '128');
    expect(username.closest('form')).not.toBeNull();
  });

  it('erlaubt Einfügen und sendet das Passwort unverändert', async () => {
    const requests = stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } },
      'POST /api/auth/login': { status: 200, body: { step: 'SECOND_FACTOR' } },
    });
    await renderPage(<LoginPage />, 'Anmelden');

    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vertrauensperson.a');
    await userEvent.click(screen.getByLabelText('Passwort'));
    await userEvent.paste('  ein Passwort mit Ümlaut  ');
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('POST /api/auth/login');
    });
    expect(requests.find((r) => r.call === 'POST /api/auth/login')?.body).toEqual({
      username: 'vertrauensperson.a',
      password: '  ein Passwort mit Ümlaut  ',
    });
  });

  it('zeigt bei Fehlschlag die neutrale Meldung', async () => {
    stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } },
      'POST /api/auth/login': { status: 401, body: { status: 401, code: 'LOGIN_FAILED' } },
    });
    await renderPage(<LoginPage />, 'Anmelden');

    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vp.x');
    await userEvent.type(screen.getByLabelText('Passwort'), 'falsch');
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(LOGIN_FAILED);
    expect(screen.getByLabelText('Passwort')).toHaveValue('');
  });

  it('verweist bei wiederholtem Scheitern auf den Administrator (003 FR-020)', async () => {
    stubServer({
      'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } },
      'POST /api/auth/login': { status: 401, body: { status: 401, code: 'LOGIN_FAILED' } },
    });
    await renderPage(<LoginPage />, 'Anmelden');

    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vp.x');
    await userEvent.type(screen.getByLabelText('Passwort'), 'falsch');
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Wenn die Anmeldung wiederholt scheitert, wenden Sie sich an Ihren Administrator.',
    );
  });

  it('weist auf das technisch notwendige Geräte-Cookie hin', async () => {
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } } });

    await renderPage(<LoginPage />, 'Anmelden');

    expect(screen.getByText(/technisch notwendige Cookies/)).toBeVisible();
  });

  it('verweist auf das Zurücksetzen mit Rücksetzcode (003 US2)', async () => {
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } } });

    await renderPage(<LoginPage />, 'Anmelden');

    expect(
      screen.getByRole('link', { name: 'Zugang verloren? Mit Rücksetzcode neu einrichten' }),
    ).toHaveAttribute('href', '/zugang-zuruecksetzen');
  });

  it('sagt nach Ablauf der Sitzung, dass Eingaben als Entwurf gesichert sind (025 FR-013)', async () => {
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS' } } });
    render(
      <MemoryRouter initialEntries={['/anmelden?grund=abgelaufen']}>
        <SessionProvider>
          <LoginPage />
        </SessionProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText(/Ihre Sitzung ist abgelaufen/)).toHaveTextContent(
      'Eingaben in Mandatsformularen sind als Entwurf gesichert',
    );
  });
});
