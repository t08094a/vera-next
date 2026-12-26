/**
 * Tests of the creation page without stored name and phone (spec 023 tasks.md T025; FR-007,
 * FR-012).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

  it('bietet einen offenen Entwurf für ein neues Mandat vor dem leeren Formular an (025 FR-003)', async () => {
    const summary = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'MANDATE_CREATE',
      mandateId: null,
      objectId: null,
      policyholder: 'Hof Sonnleiten',
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
      unchangedDays: 0,
    };
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      'GET /api/drafts': { status: 200, body: { drafts: [summary] } },
      [`GET /api/drafts/${summary.id}`]: {
        status: 200,
        body: {
          ...summary,
          baseVersion: null,
          mandateChanged: false,
          values: { lastName: 'Hof Sonnleiten', directDebit: false },
        },
      },
    });
    renderCreate();

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(screen.getByLabelText('Nachname')).toHaveValue('Hof Sonnleiten');
    expect(screen.getByRole('radio', { name: 'Nein' })).toBeChecked();
  });

  it('sichert die Eingaben eines neuen Mandats als Entwurf (025 FR-002)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      'GET /api/drafts': { status: 200, body: { drafts: [] } },
      'PUT /api/drafts': {
        status: 200,
        body: { id: 'DDDDDDDDDDDDDDDDDDDDDD', savedAt: '2026-12-23T13:05:00Z' },
      },
      'POST /api/drafts/DDDDDDDDDDDDDDDDDDDDDD/saved': { status: 204 },
    });
    renderCreate();
    const name = await screen.findByLabelText('Nachname');
    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('GET /api/drafts');
    });

    await userEvent.type(name, 'Hof');

    expect(await screen.findByText(/Entwurf gesichert um/, {}, { timeout: 4000 })).toBeVisible();
    expect(requests.find((r) => r.call === 'PUT /api/drafts')?.body).toMatchObject({
      form: 'MANDATE_CREATE',
      mandateId: null,
      values: { lastName: 'Hof' },
    });
  });
});
