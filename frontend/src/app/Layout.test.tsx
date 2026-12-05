/**
 * Tests of the page frame: the one-time notice after an unlock (003 tasks.md T055, FR-009,
 * contracts/ui.md: Anmeldung).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer } from '../test/session';
import { Layout } from './Layout';
import { SessionProvider } from './SessionContext';

/** The notice of the session state. */
const NOTICE = {
  kind: 'UNLOCKED',
  lockedAt: '2026-11-25T08:00:00Z',
  unlockedAt: '2026-11-26T09:30:00Z',
};

/**
 * Renders the frame with a start page.
 */
function renderFrame(): void {
  const router = createMemoryRouter(
    [{ element: <Layout />, children: [{ path: '/', element: <h1>Startseite</h1> }] }],
    { initialEntries: ['/'] },
  );
  render(
    <SessionProvider>
      <RouterProvider router={router} />
    </SessionProvider>,
  );
}

/**
 * The session state of a logged in trusted person.
 *
 * @param notice the notice, if any
 * @returns the answer
 */
function session(notice?: typeof NOTICE): StubAnswer {
  return {
    status: 200,
    body: {
      step: 'AUTHENTICATED',
      username: 'vertrauensperson.a',
      roles: ['TRUSTED_PERSON'],
      ...(notice === undefined ? {} : { notice }),
    },
  };
}

describe('Layout', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt den Hinweis nach Entsperrung bis „Verstanden“', async () => {
    const answers: Record<string, StubAnswer> = {
      'GET /api/auth/session': session(NOTICE),
      'POST /api/account/notice/acknowledgement': { status: 204 },
    };
    const requests = stubServer(answers);
    renderFrame();

    const notice = await screen.findByRole('region', { name: 'Hinweis zu Ihrem Konto' });
    expect(notice).toHaveTextContent(
      'Ihr Konto war vom 25.11.2026, 09:00 bis 26.11.2026, 10:30 gesperrt.',
    );
    expect(notice).not.toHaveTextContent(/admin|Vermerk|Grund/i);
    expect(screen.getByRole('heading', { name: 'Startseite' })).toBeVisible();

    answers['GET /api/auth/session'] = session();
    await userEvent.click(screen.getByRole('button', { name: 'Verstanden' }));

    await waitFor(() => {
      expect(screen.queryByRole('region', { name: 'Hinweis zu Ihrem Konto' })).toBeNull();
    });
    expect(requests.map((r) => r.call)).toContain('POST /api/account/notice/acknowledgement');
  });

  it('zeigt ohne Hinweis nichts', async () => {
    stubServer({ 'GET /api/auth/session': session() });
    renderFrame();

    expect(await screen.findByRole('button', { name: 'Abmelden' })).toBeVisible();
    expect(screen.queryByRole('region', { name: 'Hinweis zu Ihrem Konto' })).toBeNull();
  });
});
