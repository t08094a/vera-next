/**
 * Tests of the code entry of the account creation (002 tasks.md T033; US2; FR-008, FR-009, FR-010,
 * FR-025; contracts/ui.md: Kontoanlage).
 */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { RegistrationCodePage } from './RegistrationCodePage';

/** The session of an anonymous browser. */
const ANONYMOUS = {
  'GET /api/auth/session': { status: 200, body: { step: 'ANONYMOUS', roles: [] } },
};

describe('RegistrationCodePage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('zeigt die Datenschutzhinweise vor dem Codefeld', async () => {
    stubServer(ANONYMOUS);

    await renderPage(<RegistrationCodePage />, 'Konto mit Einladungscode anlegen');

    const notice = screen.getByRole('heading', { name: 'Datenschutzhinweise' });
    const field = screen.getByLabelText('Einladungscode');
    expect(notice.compareDocumentPosition(field) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(screen.getAllByText(/Ringstraße 6/, { selector: 'p' }).length).toBeGreaterThan(0);
    expect(screen.getByRole('heading', { name: /Widerspruchsrecht/ })).toBeVisible();
  });

  it('bietet das Codefeld für Einfügen und Großbuchstaben an', async () => {
    stubServer(ANONYMOUS);

    await renderPage(<RegistrationCodePage />, 'Konto mit Einladungscode anlegen');

    const field = screen.getByLabelText('Einladungscode');
    expect(field).toHaveAttribute('autocomplete', 'one-time-code');
    expect(field).toHaveAttribute('autocapitalize', 'characters');
    expect(field).toHaveAttribute('spellcheck', 'false');
    expect(field).toHaveAttribute('maxlength', '32');
  });

  it('sendet den Code wie eingegeben', async () => {
    const requests = stubServer({
      ...ANONYMOUS,
      'POST /api/registration/invitation': {
        status: 200,
        body: { step: 'REGISTRATION_PASSWORD', username: 'vp-abcdefgh', roles: [] },
      },
    });

    await renderPage(<RegistrationCodePage />, 'Konto mit Einladungscode anlegen');
    await userEvent.type(screen.getByLabelText('Einladungscode'), 'k7qm 4xht-9wrp');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === 'POST /api/registration/invitation')?.body).toEqual({
        code: 'k7qm 4xht-9wrp',
      });
    });
  });

  it('antwortet neutral auf einen ungültigen Code', async () => {
    stubServer({
      ...ANONYMOUS,
      'POST /api/registration/invitation': {
        status: 400,
        body: { status: 400, code: 'INVITATION_REJECTED' },
      },
    });

    await renderPage(<RegistrationCodePage />, 'Konto mit Einladungscode anlegen');
    await userEvent.type(screen.getByLabelText('Einladungscode'), 'AAAA-AAAA-AAAA');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Der Code ist nicht gültig. Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.',
    );
  });

  it('nennt die Wartezeit nach zu vielen Versuchen', async () => {
    stubServer({
      ...ANONYMOUS,
      'POST /api/registration/invitation': {
        status: 429,
        body: { status: 429, code: 'TOO_MANY_ATTEMPTS', retryAfterSeconds: 30 },
      },
    });

    await renderPage(<RegistrationCodePage />, 'Konto mit Einladungscode anlegen');
    await userEvent.type(screen.getByLabelText('Einladungscode'), 'AAAA-AAAA-AAAA');
    await userEvent.click(screen.getByRole('button', { name: 'Code prüfen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Zu viele Versuche/);
  });
});
