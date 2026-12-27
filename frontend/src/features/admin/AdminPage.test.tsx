/**
 * Tests of the frame of the pages of the administration (031 tasks.md T063, FR-007).
 */
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import { AdminPage } from './AdminPage';

describe('AdminPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Navigation, Hinweise und Inhalt nacheinander, der Reihe nach vorgelesen', async () => {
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
      <MemoryRouter initialEntries={['/verwaltung/freigaben']}>
        <AdminPage>
          <h1>Freigaben</h1>
        </AdminPage>
      </MemoryRouter>,
    );

    const note = await screen.findByRole('note');
    const navigation = screen.getByRole('navigation', { name: 'Verwaltung' });
    const heading = screen.getByRole('heading', { level: 1 });
    expect(navigation).not.toContainElement(note);
    expect(navigation.compareDocumentPosition(note)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    expect(note.compareDocumentPosition(heading)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    expect(screen.getByRole('link', { name: 'Freigaben' })).toHaveAttribute('aria-current', 'page');
  });

  it('gibt den bekannten Stand der Seite an die Navigation weiter', () => {
    render(
      <MemoryRouter>
        <AdminPage attention>
          <h1>Aufbewahrung</h1>
        </AdminPage>
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: /Aufbewahrung.*Aktion erforderlich/ })).toBeVisible();
  });
});
