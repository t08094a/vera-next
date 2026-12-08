/**
 * Tests of the navigation of the administration (004 tasks.md T019, contracts/ui.md: Routen).
 */
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { describe, expect, it } from 'vitest';
import { AdminNav } from './AdminNav';

describe('AdminNav', () => {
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
});
