/**
 * Tests of the navigation of the administration (004 tasks.md T019, contracts/ui.md: Routen; 006
 * tasks.md T021).
 */
import { render, screen } from '@testing-library/react';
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

    expect(
      await screen.findByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ }),
    ).toBeVisible();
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
});
