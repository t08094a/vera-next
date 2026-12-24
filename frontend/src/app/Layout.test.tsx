/**
 * Tests of the page frame: the one-time notice after an unlock (003 tasks.md T055, FR-009,
 * contracts/ui.md: Anmeldung) and the title with the short name (006 tasks.md T025).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { FLUSH_EVENT } from '../features/drafts/useDraft';
import { navigation } from '../shared/api/client';
import { stubServer, type StubAnswer } from '../test/session';
import { Layout } from './Layout';
import { OrganisationProvider } from './OrganisationContext';
import { SessionProvider } from './SessionContext';
import { TrustedPersonProvider } from '../features/settings/TrustedPersonContext';

/** The notice of the session state. */
const NOTICE = {
  kind: 'UNLOCKED',
  lockedAt: '2026-11-25T08:00:00Z',
  unlockedAt: '2026-11-26T09:30:00Z',
};

/** Public details of the test organisation. */
const ORGANISATION = {
  name: 'Verein <für> „Brandfälle“ & Co.',
  shortName: 'BF & Co',
  accessContact: { label: 'Geschäftsstelle', email: 'zugang@example.org' },
};

/**
 * Renders the frame with a start page.
 *
 * @param withOrganisation whether the organisation context surrounds the frame
 */
function renderFrame(withOrganisation = false): void {
  const router = createMemoryRouter(
    [{ element: <Layout />, children: [{ path: '/', element: <h1>Startseite</h1> }] }],
    { initialEntries: ['/'] },
  );
  const frame = <RouterProvider router={router} />;
  render(
    <SessionProvider>
      {withOrganisation ? <OrganisationProvider>{frame}</OrganisationProvider> : frame}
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

  it('weist ohne Name und Telefon auf die Einstellungen hin, bis sie gespeichert sind (023 FR-012)', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/trusted-person/details': { status: 200, body: { complete: false, version: 0 } },
    });
    const router = createMemoryRouter(
      [{ element: <Layout />, children: [{ path: '/', element: <h1>Startseite</h1> }] }],
      { initialEntries: ['/'] },
    );
    render(
      <SessionProvider>
        <TrustedPersonProvider>
          <RouterProvider router={router} />
        </TrustedPersonProvider>
      </SessionProvider>,
    );

    const notice = await screen.findByText(/Bitte tragen Sie Ihren Namen und Ihre Telefonnummer/);
    expect(notice).toHaveTextContent('keine Mandate anlegen und keine Versionen abschließen');
    expect(screen.getAllByRole('link', { name: 'Einstellungen' }).length).toBeGreaterThan(0);
  });

  it('zeigt bei nicht lesbaren Angaben den Hinweis auf den Administrator (023 FR-011)', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/trusted-person/details': {
        status: 409,
        body: { status: 409, code: 'DETAILS_UNREADABLE' },
      },
    });
    const router = createMemoryRouter(
      [{ element: <Layout />, children: [{ path: '/', element: <h1>Startseite</h1> }] }],
      { initialEntries: ['/'] },
    );
    render(
      <SessionProvider>
        <TrustedPersonProvider>
          <RouterProvider router={router} />
        </TrustedPersonProvider>
      </SessionProvider>,
    );

    expect(await screen.findByText(/können nicht gelesen werden/)).toBeVisible();
    expect(screen.queryByText(/Bitte tragen Sie Ihren Namen/)).toBeNull();
  });

  it('zeigt mit vollständigen Angaben keinen Hinweis (023 FR-012)', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
    });
    const router = createMemoryRouter(
      [{ element: <Layout />, children: [{ path: '/', element: <h1>Startseite</h1> }] }],
      { initialEntries: ['/'] },
    );
    render(
      <SessionProvider>
        <TrustedPersonProvider>
          <RouterProvider router={router} />
        </TrustedPersonProvider>
      </SessionProvider>,
    );

    expect(await screen.findByRole('link', { name: 'Einstellungen' })).toBeVisible();
    expect(screen.queryByText(/Bitte tragen Sie Ihren Namen/)).toBeNull();
  });

  it('zeigt ohne Hinweis nichts', async () => {
    stubServer({ 'GET /api/auth/session': session() });
    renderFrame();

    expect(await screen.findByRole('button', { name: 'Abmelden' })).toBeVisible();
    expect(screen.queryByRole('region', { name: 'Hinweis zu Ihrem Konto' })).toBeNull();
  });

  it('zeigt Kopfzeile und Fenstertitel mit dem Kurznamen', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/organisation': { status: 200, body: ORGANISATION },
    });
    renderFrame(true);

    expect(await screen.findByText('VERA next – BF & Co')).toBeVisible();
    await waitFor(() => {
      expect(document.title).toBe('VERA next – BF & Co');
    });
  });

  it('zeigt ohne Organisation nur „VERA next“', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/organisation': { status: 204 },
    });
    renderFrame(true);

    expect(await screen.findByRole('button', { name: 'Abmelden' })).toBeVisible();
    expect(screen.getByText('VERA next')).toBeVisible();
    expect(document.title).toBe('VERA next');
  });

  it('zeigt das Programm-Logo nur als Bild mit dem Namen als Alternativtext (022 FR-007)', async () => {
    const checksum = 'a'.repeat(64);
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/organisation': { status: 200, body: { ...ORGANISATION, programLogo: checksum } },
    });
    renderFrame(true);

    const logo = await screen.findByRole('img', { name: ORGANISATION.name });
    expect(logo).toHaveAttribute('src', `/api/organisation/logo?v=${checksum}`);
    expect(document.querySelector('svg, object, iframe, embed')).toBeNull();
  });

  it('zeigt ohne oder mit ungültiger Prüfsumme kein Logo (022 FR-007)', async () => {
    stubServer({
      'GET /api/auth/session': session(),
      'GET /api/organisation': {
        status: 200,
        body: { ...ORGANISATION, programLogo: 'javascript:alert(1)' },
      },
    });
    renderFrame(true);

    expect(await screen.findByText('VERA next – BF & Co')).toBeVisible();
    expect(screen.queryByRole('img')).toBeNull();
  });

  describe('Abmelden (025 FR-014)', () => {
    it('meldet ohne offene Entwürfe sofort ab, auch wenn gespeicherte bleiben', async () => {
      const toLogin = vi.spyOn(navigation, 'toLogin').mockImplementation(() => undefined);
      const requests = stubServer({
        'GET /api/auth/session': session(),
        'GET /api/drafts/count': { status: 200, body: { count: 2, newMandates: 0, open: 0 } },
        'POST /api/auth/logout': { status: 204 },
      });
      renderFrame();

      await userEvent.click(await screen.findByRole('button', { name: 'Abmelden' }));

      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('POST /api/auth/logout');
      });
      expect(screen.queryByRole('alertdialog', { name: 'Abmelden?' })).toBeNull();
      expect(toLogin).toHaveBeenCalled();
      toLogin.mockRestore();
    });

    it('nennt vor dem Abmelden die Zahl der Entwürfe und lässt abbrechen', async () => {
      const requests = stubServer({
        'GET /api/auth/session': session(),
        'GET /api/drafts/count': { status: 200, body: { count: 5, newMandates: 1, open: 3 } },
        'POST /api/auth/logout': { status: 204 },
      });
      renderFrame();

      await userEvent.click(await screen.findByRole('button', { name: 'Abmelden' }));

      const dialog = await screen.findByRole('alertdialog', { name: 'Abmelden?' });
      expect(dialog).toHaveTextContent('3 Entwürfe bleiben auf dem Server erhalten');
      expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
      await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
      expect(screen.queryByRole('alertdialog')).toBeNull();
      expect(requests.map((r) => r.call)).not.toContain('POST /api/auth/logout');
    });

    it('zeigt den Menüpunkt „Meine Entwürfe“ mit Anzahl', async () => {
      stubServer({
        'GET /api/auth/session': session(),
        'GET /api/drafts/count': { status: 200, body: { count: 2, newMandates: 0, open: 1 } },
      });
      renderFrame();

      expect(await screen.findByRole('link', { name: 'Meine Entwürfe (2)' })).toHaveAttribute(
        'href',
        '/entwuerfe',
      );
    });

    it('warnt, wenn die letzten Eingaben nicht gesichert werden konnten oder die Anzahl fehlt', async () => {
      /**
       * An open form whose last save failed.
       *
       * @param event the flush event
       */
      const failingForm = (event: Event): void => {
        (event as CustomEvent<{ pending: Promise<boolean>[] }>).detail.pending.push(
          Promise.resolve(false),
        );
      };
      window.addEventListener(FLUSH_EVENT, failingForm);
      stubServer({
        'GET /api/auth/session': session(),
        'GET /api/drafts/count': { status: 503, body: { code: 'X' } },
      });
      renderFrame();

      await userEvent.click(await screen.findByRole('button', { name: 'Abmelden' }));

      const dialog = await screen.findByRole('alertdialog', { name: 'Abmelden?' });
      expect(dialog).toHaveTextContent('konnten nicht als Entwurf gesichert werden');
      expect(dialog).toHaveTextContent('Ob Entwürfe vorliegen, konnte nicht geprüft werden.');
      window.removeEventListener(FLUSH_EVENT, failingForm);
    });
  });
});
