/**
 * Tests of the dialog „Version abschließen“ without stored name and phone (spec 023 tasks.md T025;
 * FR-007, FR-012).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { stubServer } from '../../test/session';
import { testMandate } from '../../test/mandates';
import { TrustedPersonProvider } from '../settings/TrustedPersonContext';
import { CloseVersionDialog } from './CloseVersionDialog';

/** The session of a logged in trusted person. */
const SESSION = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

/**
 * Renders the dialog of version 1 with session and details context.
 */
function renderDialog(): void {
  render(
    <MemoryRouter>
      <SessionProvider>
        <TrustedPersonProvider>
          <CloseVersionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />
        </TrustedPersonProvider>
      </SessionProvider>
    </MemoryRouter>,
  );
}

describe('CloseVersionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sperrt den Abschluss ohne Name und Telefon und verweist auf die Einstellungen', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: false, version: 0 } },
    });
    renderDialog();

    expect(
      await screen.findByText(/bis dahin lässt sich die Version nicht abschließen/),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: 'Einstellungen' })).toHaveAttribute(
      'href',
      '/einstellungen',
    );
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeDisabled();
  });

  it('erklärt die Ablehnung TRUSTED_PERSON_INCOMPLETE des Servers', async () => {
    const answers = {
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [`POST /api/mandates/${testMandate().id}/versions/open/close`]: {
        status: 409,
        body: { status: 409, code: 'TRUSTED_PERSON_INCOMPLETE' },
      },
    };
    stubServer(answers);
    renderDialog();

    await userEvent.click(await screen.findByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'wenn Sie Ihren Namen und Ihre Telefonnummer in den Einstellungen eingetragen haben',
    );
  });
});
