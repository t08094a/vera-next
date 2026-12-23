/**
 * Tests of the creation page without stored name and phone (spec 023 tasks.md T025; FR-007,
 * FR-012).
 */
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { stubServer } from '../../test/session';
import { TrustedPersonProvider } from '../settings/TrustedPersonContext';
import { MandateCreatePage } from './MandateCreatePage';

/** The session of a logged in trusted person. */
const SESSION = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

/**
 * Renders the creation page with session and details context.
 */
function renderCreate(): void {
  render(
    <MemoryRouter>
      <SessionProvider>
        <TrustedPersonProvider>
          <MandateCreatePage />
        </TrustedPersonProvider>
      </SessionProvider>
    </MemoryRouter>,
  );
}

describe('MandateCreatePage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt ohne Name und Telefon den Hinweis statt des Formulars (023 FR-007)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: false, version: 0 } },
    });
    renderCreate();

    const note = await screen.findByText(/bis dahin können Sie keine Mandate anlegen/);
    expect(note).toHaveAttribute('role', 'note');
    expect(screen.getByRole('link', { name: 'Einstellungen' })).toHaveAttribute(
      'href',
      '/einstellungen',
    );
    expect(screen.queryByRole('button', { name: 'Mandat anlegen' })).toBeNull();
  });

  it('zeigt mit vollständigen Angaben das Formular', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
    });
    renderCreate();

    expect(await screen.findByRole('button', { name: 'Mandat anlegen' })).toBeVisible();
    expect(screen.queryByText(/keine Mandate anlegen/)).toBeNull();
  });
});
