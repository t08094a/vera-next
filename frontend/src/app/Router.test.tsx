/**
 * Tests of the app skeleton (001 tasks.md T035, 002 tasks.md T021, 003 tasks.md T017;
 * contracts/ui.md: Routen, Sitzung und Datenschutz; 002 and 003 contracts/ui.md: Routen).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi, type MockInstance } from 'vitest';
import { hasPendingCheck, takePendingCheck, watchCheckLink } from '../features/check/checkLink';
import { navigation } from '../shared/api/client';
import { listPage } from '../test/mandateList';
import { reloadWhenRestoredFromCache } from './pageCache';
import { HOME_BY_STEP, routes } from './Router';
import { SessionProvider } from './SessionContext';

/** Login step as used by the session endpoint. */
type Step = keyof typeof HOME_BY_STEP;

/** Role of an account as used by the session endpoint. */
type Role =
  | 'TRUSTED_PERSON'
  | 'ADMINISTRATOR'
  | 'EXPORT'
  | 'DIRECT_DEBIT'
  | 'OFFICE_MANAGER'
  | 'OFFICE_CLERK';

/**
 * Lets the session endpoint answer with the given step and records all requests.
 *
 * @param step the login step of the session
 * @param roles the roles of the account
 * @returns the captured request paths and methods
 */
function stubSession(step: Step, roles: readonly Role[] = ['TRUSTED_PERSON']): string[] {
  const requests: string[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string, init: RequestInit) => {
      requests.push(`${init.method ?? 'GET'} ${url}`);
      if (url === '/api/auth/logout') {
        return Promise.resolve(new Response(null, { status: 204 }));
      }
      // Lists of the account page; answering them with the session state made the page crash on
      // slower machines (CI) before the assertion ran.
      if (url === '/api/admin/retention') {
        return Promise.resolve(
          new Response('{"holds":[]}', {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      if (url === '/api/contribution') {
        return Promise.resolve(
          new Response(
            '{"today":"2026-12-11","earliestReferenceDate":"2025-01-01",' +
              '"suggestedReferenceDate":"2025-12-31","earliestDueDate":"2026-12-15","latestDueDate":"2027-01-10",' +
              '"creditor":null,"remittanceExample":"","creditorNotice":null,' +
              '"creditorChecked":false,"fiscalYears":[]}',
            { status: 200, headers: { 'Content-Type': 'application/json' } },
          ),
        );
      }
      if (url === '/api/exports/options') {
        return Promise.resolve(
          new Response('{"fullExportEnabled":false}', {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      if (
        url.startsWith('/api/admin/') ||
        url.startsWith('/api/account/') ||
        url.startsWith('/api/exports')
      ) {
        return Promise.resolve(
          new Response('[]', { status: 200, headers: { 'Content-Type': 'application/json' } }),
        );
      }
      if (url.includes('/position-proposals') || url.startsWith('/api/office/other-positions')) {
        return Promise.resolve(
          new Response(
            '{"items":[],"proposals":[],"rows":[],"page":0,"pageSize":50,"totalItems":0,"open":0,"unseen":0,"totalRows":0,"mandates":0,"unreadable":0}',
            { status: 200, headers: { 'Content-Type': 'application/json' } },
          ),
        );
      }
      if (url.startsWith('/api/office/notices?') || url === '/api/mandates/queries') {
        return Promise.resolve(
          new Response('{"items":[],"page":0,"size":50,"totalItems":0,"mandates":[]}', {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      if (url.startsWith('/api/mandates/transfers') || url.startsWith('/api/absence-transfers')) {
        return Promise.resolve(
          new Response('{"incoming":0,"transfers":[],"persons":[],"mandates":[],"recipients":[]}', {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      if (url.startsWith('/api/mandates')) {
        return Promise.resolve(
          new Response(JSON.stringify(listPage([]).body), {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify({ step, username: 'vertrauensperson.a', roles }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      );
    }),
  );
  return requests;
}

/**
 * Renders the app at the given path.
 *
 * @param path the start path
 * @returns the memory router
 */
function renderAt(path: string): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  render(
    <SessionProvider>
      <RouterProvider router={router} />
    </SessionProvider>,
  );
  return router;
}

describe('Router', () => {
  let toLogin: MockInstance<() => void>;

  beforeEach(() => {
    toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it.each([
    ['ANONYMOUS', '/mandate', '/anmelden'],
    ['ANONYMOUS', '/pruefung', '/anmelden'],
    ['PASSWORD_CHANGE', '/mandate', '/erstanmeldung/passwort'],
    ['PASSKEY_ENROLLMENT', '/anmelden', '/erstanmeldung/passkey'],
    ['SECOND_FACTOR', '/konto', '/anmelden/zweiter-faktor'],
    ['AUTHENTICATED', '/anmelden', '/mandate'],
    ['AUTHENTICATED', '/gibt-es-nicht', '/mandate'],
  ] as const)('leitet im Schritt %s von %s nach %s um', async (step, from, to) => {
    stubSession(step);

    const router = renderAt(from);

    await waitFor(() => {
      expect(router.state.location.pathname).toBe(to);
    });
  });

  it.each([
    ['/mandate'],
    ['/mandate/neu'],
    ['/mandate/AAAAAAAAAAAAAAAAAAAAAA'],
    ['/mandate/AAAAAAAAAAAAAAAAAAAAAA/bearbeiten'],
    ['/konto'],
  ])('erlaubt %s nach vollständiger Anmeldung', async (path) => {
    stubSession('AUTHENTICATED');

    const router = renderAt(path);

    await screen.findByRole('main');
    expect(router.state.location.pathname).toBe(path);
  });

  it.each([
    ['REGISTRATION_PASSWORD', ['TRUSTED_PERSON'], '/anmelden', '/konto-anlegen/passwort'],
    ['REGISTRATION_PASSKEY', ['TRUSTED_PERSON'], '/konto-anlegen', '/konto-anlegen/passkey'],
    ['RESET_PASSWORD', [], '/anmelden', '/zugang-zuruecksetzen/passwort'],
    ['RESET_PASSWORD', [], '/zugang-zuruecksetzen', '/zugang-zuruecksetzen/passwort'],
    ['RESET_PASSKEY', [], '/mandate', '/zugang-zuruecksetzen/passkey'],
    ['RESET_PASSKEY', [], '/zugang-zuruecksetzen/passwort', '/zugang-zuruecksetzen/passkey'],
    ['ANONYMOUS', [], '/zugang-zuruecksetzen/passkey', '/anmelden'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/zugang-zuruecksetzen', '/mandate'],
    ['AWAITING_APPROVAL', ['TRUSTED_PERSON'], '/mandate', '/freigabe-ausstehend'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/mandate', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/anmelden', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/verwaltung/einladungen', '/mandate'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'TRUSTED_PERSON'], '/anmelden', '/mandate'],
    ['AUTHENTICATED', ['EXPORT'], '/anmelden', '/export'],
    ['AUTHENTICATED', ['EXPORT'], '/mandate', '/export'],
    ['AUTHENTICATED', ['EXPORT'], '/verwaltung/freigaben', '/export'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/export', '/mandate'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/export', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'EXPORT'], '/anmelden', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['DIRECT_DEBIT'], '/anmelden', '/beitragseinzug'],
    ['AUTHENTICATED', ['DIRECT_DEBIT'], '/export', '/beitragseinzug'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/beitragseinzug', '/mandate'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/beitragseinzug', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['DIRECT_DEBIT'], '/verwaltung/beitragseinzug', '/beitragseinzug'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/anmelden', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/mandate', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_CLERK', 'EXPORT'], '/anmelden', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'OFFICE_MANAGER'], '/anmelden', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['TRUSTED_PERSON', 'OFFICE_MANAGER'], '/anmelden', '/mandate'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/geschaeftsstelle', '/mandate'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/geschaeftsstelle/meldungen/a', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['EXPORT'], '/geschaeftsstelle', '/export'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/geschaeftsstelle/vorschlaege', '/geschaeftsstelle'],
    [
      'AUTHENTICATED',
      ['OFFICE_CLERK'],
      '/geschaeftsstelle/sonstige-positionen',
      '/geschaeftsstelle',
    ],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/geschaeftsstelle/vorschlaege', '/mandate'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/vorschlaege', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/geschaeftsstelle/uebergaben', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/fragen', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/geschaeftsstelle/fragen', '/mandate'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/geschaeftsstelle/fragen/a', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/geschaeftsstelle/uebergaben', '/verwaltung/freigaben'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/verwaltung/uebergaben', '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/mandate/uebergaben', '/geschaeftsstelle'],
  ] as const)(
    'leitet im Schritt %s mit Rollen %j von %s nach %s um',
    async (step, roles, from, to) => {
      stubSession(step, roles);

      const router = renderAt(from);

      await waitFor(() => {
        expect(router.state.location.pathname).toBe(to);
      });
    },
  );

  it.each([
    ['ANONYMOUS', ['TRUSTED_PERSON'], '/konto-anlegen'],
    ['ANONYMOUS', [], '/zugang-zuruecksetzen'],
    ['RESET_PASSWORD', [], '/zugang-zuruecksetzen/passwort'],
    ['RESET_PASSKEY', [], '/zugang-zuruecksetzen/passkey'],
    ['AWAITING_APPROVAL', ['TRUSTED_PERSON'], '/konto'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/konto'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/verwaltung/einladungen'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'TRUSTED_PERSON'], '/verwaltung/konten'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/verwaltung/aufbewahrung'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'TRUSTED_PERSON'], '/mandate/neu'],
    ['AUTHENTICATED', ['EXPORT'], '/export'],
    ['AUTHENTICATED', ['EXPORT'], '/konto'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'EXPORT'], '/export'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/geschaeftsstelle/vorschlaege'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/geschaeftsstelle/vorschlaege'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/geschaeftsstelle/sonstige-positionen'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/vorschlaege'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/geschaeftsstelle/uebergaben'],
    ['AUTHENTICATED', ['ADMINISTRATOR'], '/verwaltung/uebergaben'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/mandate/uebergaben'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/mandate/uebergaben/neu'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/fragen'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/fragen/neu'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/fragen/a'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/geschaeftsstelle/fragen'],
    ['AUTHENTICATED', ['OFFICE_MANAGER'], '/geschaeftsstelle/fragen/a'],
    ['AUTHENTICATED', ['ADMINISTRATOR', 'OFFICE_CLERK'], '/geschaeftsstelle'],
    ['AUTHENTICATED', ['OFFICE_CLERK'], '/pruefung'],
    ['AUTHENTICATED', ['TRUSTED_PERSON'], '/pruefung'],
  ] as const)('erlaubt im Schritt %s mit Rollen %j die Seite %s', async (step, roles, path) => {
    stubSession(step, roles);

    const router = renderAt(path);

    await screen.findByRole('main');
    await waitFor(() => {
      expect(router.state.location.pathname).toBe(path);
    });
  });

  it('zeigt Administratoren die Verwaltung, aber keine Mandate', async () => {
    stubSession('AUTHENTICATED', ['ADMINISTRATOR']);

    renderAt('/verwaltung/freigaben');

    expect(await screen.findByRole('link', { name: 'Verwaltung' })).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Meine Mandate' })).toBeNull();
  });

  it('zeigt Konten mit der Rolle Export nur „Export“ und das Konto', async () => {
    stubSession('AUTHENTICATED', ['EXPORT']);

    renderAt('/export');

    expect(await screen.findByRole('link', { name: 'Export' })).toBeVisible();
    expect(screen.getByRole('link', { name: 'Zugang verwalten' })).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Meine Mandate' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'Verwaltung' })).toBeNull();
  });

  it.each([['OFFICE_MANAGER'], ['OFFICE_CLERK']] as const)(
    'zeigt Konten mit der Rolle %s nur „Meldungen“, „Prüfen“ und das Konto (046 FR-002, 047)',
    async (role) => {
      stubSession('AUTHENTICATED', [role]);

      renderAt('/geschaeftsstelle');

      expect(await screen.findByRole('link', { name: 'Meldungen' })).toBeVisible();
      expect(screen.getByRole('link', { name: 'Prüfen' })).toHaveAttribute('href', '/pruefung');
      expect(screen.getByRole('link', { name: 'Zugang verwalten' })).toBeVisible();
      expect(screen.queryByRole('link', { name: 'Meine Mandate' })).toBeNull();
      expect(screen.queryByRole('link', { name: 'Verwaltung' })).toBeNull();
    },
  );

  describe('mit wartender Prüfung (047 FR-007)', () => {
    /** An invented check code. */
    const code = '10042.3.8D7B939A1BBE3AAEE08B822D64D4E576';

    beforeEach(() => {
      window.history.replaceState(null, '', `/pruefung#${code}`);
      watchCheckLink()();
    });

    afterEach(() => {
      takePendingCheck();
      window.history.replaceState(null, '', '/');
    });

    it('bittet vor der Anmeldung nur um die Anmeldung und fragt nichts ab', async () => {
      const requests = stubSession('ANONYMOUS');

      const router = renderAt('/pruefung');

      expect(
        await screen.findByText(
          'Melden Sie sich als Geschäftsstelle an, um den Versicherungsschein zu prüfen.',
        ),
      ).toBeVisible();
      expect(router.state.location.pathname).toBe('/anmelden');
      expect(hasPendingCheck()).toBe(true);
      expect(requests.join()).not.toContain('/api/office/');
    });

    it('bleibt während der Anmeldung beim Schritt der Anmeldung', async () => {
      stubSession('SECOND_FACTOR', ['OFFICE_CLERK']);

      const router = renderAt('/pruefung');

      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/anmelden/zweiter-faktor');
      });
      expect(hasPendingCheck()).toBe(true);
    });

    it.each([
      [['OFFICE_CLERK'], 1],
      [['TRUSTED_PERSON', 'OFFICE_MANAGER'], 1],
      [['TRUSTED_PERSON'], 0],
    ] as const)('öffnet nach der Anmeldung mit %j die Prüfung', async (roles, checks) => {
      const requests = stubSession('AUTHENTICATED', roles);

      const router = renderAt('/anmelden/zweiter-faktor');

      await waitFor(() => {
        expect(hasPendingCheck()).toBe(false);
      });
      expect(router.state.location.pathname).toBe('/pruefung');
      expect(requests.filter((call) => call === 'POST /api/office/checks')).toHaveLength(checks);
    });
  });

  it('zeigt Konten mit beiden Rollen Mandate und Verwaltung', async () => {
    stubSession('AUTHENTICATED', ['ADMINISTRATOR', 'TRUSTED_PERSON']);

    renderAt('/mandate');

    expect(await screen.findByRole('link', { name: 'Meine Mandate' })).toBeVisible();
    expect(screen.getByRole('link', { name: 'Verwaltung' })).toBeVisible();
  });

  it('zeigt „Abmelden“ auf jeder Seite nach der Anmeldung', async () => {
    stubSession('AUTHENTICATED');

    renderAt('/konto');

    expect(await screen.findByRole('button', { name: 'Abmelden' })).toBeVisible();
  });

  it('zeigt „Abmelden“ auch während der Erstanmeldung', async () => {
    stubSession('PASSWORD_CHANGE');

    renderAt('/erstanmeldung/passwort');

    expect(await screen.findByRole('button', { name: 'Abmelden' })).toBeVisible();
  });

  it('zeigt vor der Anmeldung kein „Abmelden“', async () => {
    stubSession('ANONYMOUS');

    renderAt('/anmelden');

    await screen.findByRole('main');
    expect(screen.queryByRole('button', { name: 'Abmelden' })).toBeNull();
  });

  it('meldet ab und lädt die Anmeldeseite vollständig neu', async () => {
    const requests = stubSession('AUTHENTICATED');

    renderAt('/mandate');
    await userEvent.click(await screen.findByRole('button', { name: 'Abmelden' }));

    await waitFor(() => {
      expect(toLogin).toHaveBeenCalledOnce();
    });
    expect(requests).toContain('POST /api/auth/logout');
  });
});

describe('reloadWhenRestoredFromCache', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('lädt neu, wenn die Seite aus dem Zwischenspeicher zurückkehrt', () => {
    const reload = vi.fn();
    vi.stubGlobal('location', { reload });
    const stop = reloadWhenRestoredFromCache();

    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }));
    stop();

    expect(reload).toHaveBeenCalledOnce();
  });

  it('lädt beim normalen Aufruf nicht neu', () => {
    const reload = vi.fn();
    vi.stubGlobal('location', { reload });
    const stop = reloadWhenRestoredFromCache();

    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: false }));
    stop();

    expect(reload).not.toHaveBeenCalled();
  });
});
