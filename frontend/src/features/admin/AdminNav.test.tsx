/**
 * Tests of the navigation of the administration (004 tasks.md T019, contracts/ui.md: Routen; 006
 * tasks.md T021).
 */
import { render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { OrganisationProvider } from '../../app/OrganisationContext';
import { stubServer } from '../../test/session';
import { AdminNav } from './AdminNav';

describe('AdminNav', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('führt zu allen Seiten der Verwaltung einschließlich „Aufbewahrung“', () => {
    render(
      <MemoryRouter>
        <AdminNav />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Aufbewahrung' })).toHaveAttribute(
      'href',
      '/verwaltung/aufbewahrung',
    );
    expect(screen.getByRole('link', { name: 'Konten und Rollen' })).toBeVisible();
    expect(screen.getByRole('link', { name: 'Positionsvorlagen' })).toHaveAttribute(
      'href',
      '/verwaltung/positionsvorlagen',
    );
  });

  it('zeigt den Hinweispunkt bei angesetzter Aufhebung einer Löschsperre', async () => {
    stubServer({
      'GET /api/admin/retention': {
        status: 200,
        body: {
          holds: [
            {
              id: 'INSTANCE',
              scope: 'INSTANCE',
              reasonKind: 'CLAIM',
              note: 'Klage',
              setBy: 'admin.a',
              setAt: '2041-01-15T09:00:00Z',
              liftEffectiveAt: '2041-02-08T09:00:00Z',
            },
          ],
        },
      },
    });

    render(
      <MemoryRouter>
        <AdminNav />
      </MemoryRouter>,
    );

    const link = await screen.findByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ });
    expect(link).toBeVisible();
    // The sign does not rely on colour (031 FR-007).
    expect(within(link).getByText('!')).toBeVisible();
  });

  it('markiert den Beitragseinzug bei geänderten Gläubigerdaten (vier Augen, 009)', async () => {
    stubServer({
      'GET /api/admin/contribution/settings': {
        status: 200,
        body: {
          version: 2,
          creditor: null,
          fiscalYearStart: '01-01',
          remittance: 'Beitrag',
          premiumRates: [],
          formatVersions: [],
          reductionCutoffs: [],
          lastChangedAt: null,
          lastChangedBy: null,
          creditorNotice: {
            creditorVersion: 2,
            changedAt: null,
            changedBy: 'admin.b',
            before: null,
            after: null,
          },
        },
      },
    });

    render(
      <MemoryRouter>
        <AdminNav />
      </MemoryRouter>,
    );

    expect(
      await screen.findByRole('link', { name: /Beitragseinzug.*Aktion erforderlich/ }),
    ).toHaveAttribute('href', '/verwaltung/beitragseinzug');
  });

  it('führt zu den Übergaben bei Ausfall (049)', () => {
    stubServer({});

    render(
      <MemoryRouter>
        <AdminNav />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Übergaben bei Ausfall' })).toHaveAttribute(
      'href',
      '/verwaltung/uebergaben',
    );
  });

  it('führt zuerst zur Organisation und markiert sie, solange sie fehlt', async () => {
    stubServer({ 'GET /api/organisation': { status: 204 } });

    render(
      <MemoryRouter>
        <OrganisationProvider>
          <AdminNav />
        </OrganisationProvider>
      </MemoryRouter>,
    );

    const link = await screen.findByRole('link', { name: /Organisation.*Aktion erforderlich/ });
    expect(link).toHaveAttribute('href', '/verwaltung/organisation');
    expect(screen.getAllByRole('link')[0]).toBe(link);
  });

  it('markiert die Organisation nicht, wenn sie angelegt ist', async () => {
    const requests = stubServer({
      'GET /api/organisation': {
        status: 200,
        body: {
          name: 'Testverein',
          shortName: 'TV',
          accessContact: { label: 'Büro', email: 'zugang@example.org' },
        },
      },
    });

    render(
      <MemoryRouter>
        <OrganisationProvider>
          <AdminNav />
        </OrganisationProvider>
      </MemoryRouter>,
    );

    await vi.waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('GET /api/organisation');
    });
    expect(await screen.findByRole('link', { name: 'Organisation' })).toBeVisible();
  });

  it('weist nach fremder Änderung der Organisation auf die Prüfung hin (R-19)', async () => {
    stubServer({
      'GET /api/admin/organisation': {
        status: 200,
        body: {
          name: 'Testverein',
          shortName: 'TV',
          accessContact: { label: 'Büro', email: 'zugang@example.org' },
          version: 2,
          createdAt: '2030-01-01T09:00:00Z',
          lastChangedAt: '2030-01-02T10:00:00Z',
          lastChangedBy: 'admin.b',
          reviewPending: true,
        },
      },
    });

    render(
      <MemoryRouter>
        <AdminNav />
      </MemoryRouter>,
    );

    const notice = await screen.findByRole('note');
    expect(notice).toHaveTextContent('am 02.01.2030, 11:00 von admin.b geändert');
    expect(within(notice).getByRole('link', { name: 'Angaben prüfen' })).toHaveAttribute(
      'href',
      '/verwaltung/organisation',
    );
    expect(screen.getByRole('link', { name: /Organisation.*Aktion erforderlich/ })).toBeVisible();
  });
});
