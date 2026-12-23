/**
 * Test helpers: renders a page inside the session context with a stubbed server.
 */
import { render, screen } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter } from 'react-router';
import { vi } from 'vitest';
import { OrganisationProvider } from '../app/OrganisationContext';
import { SessionProvider } from '../app/SessionContext';

/** A stubbed answer of the server. */
export interface StubAnswer {
  /** HTTP status. */
  readonly status: number;
  /** JSON body, if any. */
  readonly body?: unknown;
}

/** Recorded request of the stubbed server. */
export interface StubRequest {
  /** Method and path, for example `POST /api/auth/login`. */
  readonly call: string;
  /** Parsed JSON body, or the form data of a multipart request, if any. */
  readonly body: unknown;
}

/**
 * Replaces fetch with a server that answers per `METHOD path`.
 *
 * @param answers answers per `METHOD path`; unknown requests get 404
 * @returns the recorded requests
 */
export function stubServer(answers: Readonly<Record<string, StubAnswer>>): StubRequest[] {
  const requests: StubRequest[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string, init: RequestInit) => {
      const call = `${init.method ?? 'GET'} ${url}`;
      const body =
        typeof init.body === 'string'
          ? (JSON.parse(init.body) as unknown)
          : init.body instanceof FormData
            ? init.body
            : undefined;
      requests.push({ call, body });
      const answer = answers[call] ?? { status: 404, body: { status: 404, code: 'NOT_FOUND' } };
      const headers = {
        'Content-Type': answer.status >= 400 ? 'application/problem+json' : 'application/json',
      };
      return Promise.resolve(
        answer.status === 204
          ? new Response(null, { status: 204 })
          : new Response(JSON.stringify(answer.body ?? {}), { status: answer.status, headers }),
      );
    }),
  );
  return requests;
}

/**
 * Renders a page inside a router and the session context and waits until the session is loaded.
 *
 * @param page the page
 * @param heading the heading that shows the page is rendered
 * @param withOrganisation whether the page also gets the organisation context, which loads
 *     `GET /api/organisation` (006)
 */
export async function renderPage(
  page: ReactElement,
  heading: string,
  withOrganisation = false,
): Promise<void> {
  render(
    <MemoryRouter>
      <SessionProvider>
        {withOrganisation ? <OrganisationProvider>{page}</OrganisationProvider> : page}
      </SessionProvider>
    </MemoryRouter>,
  );
  await screen.findByRole('heading', { name: heading });
}
