/**
 * Tests of the completeness of the own details (spec 023 FR-007, FR-011, FR-012; code review 023).
 */
import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { AuthState } from '../../app/SessionContext';
import { stubServer } from '../../test/session';
import { TrustedPersonProvider, useTrustedPerson } from './TrustedPersonContext';

/** The session the mocked context returns; changed by the tests. */
let session: AuthState | undefined;

/**
 * The mocked session context: only the state the provider reads.
 *
 * @returns the session
 */
function mockedSession(): { state: AuthState | undefined } {
  return { state: session };
}

vi.mock('../../app/SessionContext', () => ({ useSession: mockedSession }));

/**
 * Shows the state of the context.
 *
 * @returns the state as text
 */
function Probe(): React.JSX.Element {
  const { complete, unreadable } = useTrustedPerson();
  return (
    <p>
      complete={String(complete)} unreadable={String(unreadable)}
    </p>
  );
}

/**
 * The session of a logged in trusted person.
 *
 * @param username the user name
 * @returns the session
 */
function trustedPerson(username: string): AuthState {
  return { step: 'AUTHENTICATED', username, roles: ['TRUSTED_PERSON'] };
}

/**
 * Ignores a value; placeholder until the request is pending.
 */
function ignore(): void {
  // Replaced by the resolver of the pending request.
}

describe('TrustedPersonContext', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    session = undefined;
  });

  it('meldet bei Ladefehlern „unbekannt“ statt „unvollständig“', async () => {
    stubServer({
      'GET /api/trusted-person/details': { status: 503, body: { status: 503, code: 'X' } },
    });
    session = trustedPerson('vp.a');
    render(
      <TrustedPersonProvider>
        <Probe />
      </TrustedPersonProvider>,
    );

    expect(await screen.findByText('complete=undefined unreadable=false')).toBeVisible();
  });

  it('meldet nicht lesbare Angaben als unvollständig und nicht lesbar', async () => {
    stubServer({
      'GET /api/trusted-person/details': {
        status: 409,
        body: { status: 409, code: 'DETAILS_UNREADABLE' },
      },
    });
    session = trustedPerson('vp.a');
    render(
      <TrustedPersonProvider>
        <Probe />
      </TrustedPersonProvider>,
    );

    expect(await screen.findByText('complete=false unreadable=true')).toBeVisible();
  });

  it('zeigt nach dem Wechsel des Kontos nicht den Stand des vorigen', async () => {
    stubServer({
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
    });
    session = trustedPerson('vp.a');
    const { rerender } = render(
      <TrustedPersonProvider>
        <Probe />
      </TrustedPersonProvider>,
    );
    expect(await screen.findByText('complete=true unreadable=false')).toBeVisible();

    let resolve: (value: Response) => void = ignore;
    vi.stubGlobal(
      'fetch',
      vi.fn(
        () =>
          new Promise<Response>((done) => {
            resolve = done;
          }),
      ),
    );
    session = trustedPerson('vp.b');
    rerender(
      <TrustedPersonProvider>
        <Probe />
      </TrustedPersonProvider>,
    );

    expect(screen.getByText('complete=undefined unreadable=false')).toBeVisible();
    await act(async () => {
      resolve(
        new Response(JSON.stringify({ complete: false, version: 0 }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      );
      await Promise.resolve();
    });
    expect(await screen.findByText('complete=false unreadable=false')).toBeVisible();
  });
});
