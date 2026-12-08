/**
 * Tests of the navigation of the administration (004 tasks.md T019, contracts/ui.md: Routen).
 */
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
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
});
