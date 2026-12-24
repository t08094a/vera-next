/**
 * Tests of the return to the last draft and the hint after the login (025 FR-005).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { stubServer } from '../../test/session';
import { DraftNotice, resumeTarget } from './DraftNotice';
import type { DraftSummary } from './draftsApi';

/**
 * A draft of the list.
 *
 * @param id the ID
 * @param extra fields to change
 * @returns the draft
 */
function draft(id: string, extra: Partial<DraftSummary> = {}): DraftSummary {
  return {
    id,
    form: 'MANDATE_EDIT',
    mandateId: 'MMMMMMMMMMMMMMMMMMMMMM',
    objectId: null,
    state: 'OPEN',
    savedAt: '2026-12-23T10:00:00Z',
    ...extra,
  };
}

/**
 * The session after a login.
 *
 * @param sessionEndsAt unique per login
 * @param expired whether the previous session ended by itself
 * @returns the answer
 */
function session(sessionEndsAt: string, expired: boolean) {
  return {
    status: 200,
    body: {
      step: 'AUTHENTICATED',
      username: 'vertrauensperson.a',
      roles: ['TRUSTED_PERSON'],
      sessionEndsAt,
      previousSessionExpired: expired,
      previousLogin: { at: '2026-12-23T09:00:00Z', failedAttemptsSince: 0 },
    },
  };
}

/**
 * Renders the notice on the start page.
 *
 * @returns the router
 */
function renderNotice(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      { path: '/mandate', element: <DraftNotice /> },
      { path: '/mandate/:id/bearbeiten', element: <h1>Bearbeiten</h1> },
      { path: '/entwuerfe', element: <h1>Meine Entwürfe</h1> },
    ],
    { initialEntries: ['/mandate'] },
  );
  render(
    <SessionProvider>
      <RouterProvider router={router} />
    </SessionProvider>,
  );
  return router;
}

describe('DraftNotice', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('wählt den neuesten offenen Entwurf seit der vorigen Anmeldung', () => {
    const drafts = [
      draft('a', { state: 'SAVED', savedAt: '2026-12-23T11:00:00Z' }),
      draft('b', { savedAt: '2026-12-23T10:30:00Z' }),
      draft('c', { savedAt: '2026-12-23T08:00:00Z' }),
    ];
    expect(resumeTarget(drafts, '2026-12-23T09:00:00Z')?.id).toBe('b');
    expect(resumeTarget(drafts.slice(2), '2026-12-23T09:00:00Z')).toBeUndefined();
  });

  it('führt nach abgelaufener Sitzung ins Formular des letzten Entwurfs', async () => {
    stubServer({
      'GET /api/auth/session': session('2026-12-23T20:00:00Z', true),
      'GET /api/drafts': { status: 200, body: { drafts: [draft('DDDDDDDDDDDDDDDDDDDDDD')] } },
    });
    const router = renderNotice();

    expect(await screen.findByRole('heading', { name: 'Bearbeiten' })).toBeVisible();
    expect(router.state.location.search).toBe('?entwurf=DDDDDDDDDDDDDDDDDDDDDD');
  });

  it('zeigt sonst den Hinweis mit Anzahl und lässt ihn schließen', async () => {
    stubServer({
      'GET /api/auth/session': session('2026-12-23T21:00:00Z', false),
      'GET /api/drafts': {
        status: 200,
        body: {
          drafts: [
            draft('a'),
            draft('b', { form: 'MANDATE_CREATE', mandateId: null, unchangedDays: 3 }),
          ],
        },
      },
    });
    renderNotice();

    expect(
      await screen.findByText(/Sie haben 2 Entwürfe, davon 1 für ein noch nicht angelegtes Mandat/),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: 'Meine Entwürfe' })).toHaveAttribute(
      'href',
      '/entwuerfe',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Hinweis schließen' }));
    expect(screen.queryByText(/Sie haben 2 Entwürfe/)).toBeNull();
  });

  it('zeigt ohne Entwürfe nichts', async () => {
    const requests = stubServer({
      'GET /api/auth/session': session('2026-12-23T22:00:00Z', true),
      'GET /api/drafts': { status: 200, body: { drafts: [] } },
    });
    renderNotice();

    await vi.waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('GET /api/drafts');
    });
    expect(screen.queryByRole('complementary')).toBeNull();
  });

  it('führt nicht zu Entwürfen der laufenden Anmeldung zurück', () => {
    const drafts = [draft('neu', { savedAt: '2026-12-23T19:00:00Z' }), draft('alt')];
    // Login at 12:00 (end at 20:00): the draft of 19:00 belongs to this login.
    expect(resumeTarget(drafts, '2026-12-23T09:00:00Z', '2026-12-23T20:00:00Z')?.id).toBe('alt');
  });
});
