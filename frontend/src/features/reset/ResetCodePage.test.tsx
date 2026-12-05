/**
 * Tests of the code entry of the reset (003 tasks.md T040; US2; FR-012, FR-021; contracts/ui.md:
 * Zugang zurücksetzen).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { RESET_REJECTED, ResetCodePage } from './ResetCodePage';
import { approvedResetNotice } from './resetNotice';

/** The session of an anonymous browser. */
const ANONYMOUS = {
  'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS', roles: [] } },
};

describe('ResetCodePage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt die Datenschutzhinweise vor den Feldern', async () => {
    stubServer(ANONYMOUS);

    await renderPage(<ResetCodePage />, 'Zugang zurücksetzen');

    const notice = screen.getByRole('heading', { name: 'Datenschutzhinweise' });
    const field = screen.getByLabelText('Benutzerkennung');
    expect(notice.compareDocumentPosition(field) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(screen.queryByText('TODO-VERANTWORTLICHER')).toBeNull();
  });

  it('zeigt die Ergänzung zum Zurücksetzen erst nach ihrer Freigabe', () => {
    expect(approvedResetNotice('<!-- x -->\n\nTODO-VERANTWORTLICHER\n')).toBeUndefined();
    expect(approvedResetNotice('## Zurücksetzen\n\nText')).toBe('## Zurücksetzen\n\nText');
  });

  it('setzt die Attribute der Felder', async () => {
    stubServer(ANONYMOUS);

    await renderPage(<ResetCodePage />, 'Zugang zurücksetzen');

    const username = screen.getByLabelText('Benutzerkennung');
    expect(username).toHaveAttribute('autocomplete', 'username');
    expect(username).toHaveAttribute('autocapitalize', 'none');
    expect(username).toHaveAttribute('spellcheck', 'false');
    const code = screen.getByLabelText('Rücksetzcode');
    expect(code).toHaveAttribute('autocomplete', 'one-time-code');
    expect(code).toHaveAttribute('maxlength', '32');
  });

  it('sendet Benutzerkennung und Code wie eingegeben', async () => {
    const requests = stubServer({
      ...ANONYMOUS,
      'POST /api/reset/code': {
        status: 200,
        body: { step: 'RESET_PASSWORD', username: 'vp-abcdefgh', roles: [] },
      },
    });

    await renderPage(<ResetCodePage />, 'Zugang zurücksetzen');
    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vp-abcdefgh');
    await userEvent.type(screen.getByLabelText('Rücksetzcode'), 'k7qm4xht9wrp');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/reset/code')?.body).toEqual({
        username: 'vp-abcdefgh',
        code: 'k7qm4xht9wrp',
      });
    });
  });

  it('antwortet neutral auf jede ungültige Kombination', async () => {
    stubServer({
      ...ANONYMOUS,
      'POST /api/reset/code': { status: 400, body: { status: 400, code: 'RESET_REJECTED' } },
    });

    await renderPage(<ResetCodePage />, 'Zugang zurücksetzen');
    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vp-abcdefgh');
    await userEvent.type(screen.getByLabelText('Rücksetzcode'), 'AAAA-AAAA-AAAA');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(RESET_REJECTED);
  });

  it('nennt die Wartezeit nach zu vielen Versuchen', async () => {
    stubServer({
      ...ANONYMOUS,
      'POST /api/reset/code': {
        status: 429,
        body: { status: 429, code: 'TOO_MANY_ATTEMPTS', retryAfterSeconds: 30 },
      },
    });

    await renderPage(<ResetCodePage />, 'Zugang zurücksetzen');
    await userEvent.type(screen.getByLabelText('Benutzerkennung'), 'vp-abcdefgh');
    await userEvent.type(screen.getByLabelText('Rücksetzcode'), 'AAAA-AAAA-AAAA');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Zu viele Versuche/);
  });
});
