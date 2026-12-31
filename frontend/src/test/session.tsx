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

/** Review of a mandate whose insured sums need none (040). */
const NOT_DUE = {
  due: false,
  lastReviewedOn: null,
  deferredOn: null,
  openVersion: null,
  reasons: { overdueAfterYears: null, harvestValue: null },
  yearsAfterReview: 1,
};

/**
 * Tells whether a request concerns the drafts (025), the catalog of templates (037), the review of
 * the insured sums (040), the list of signed documents (044), notices and queries of the office (046),
 * the template and proposals of positions (048), the number of offered transfers (049) or the numbers
 * of questions to the office (050) and is not stubbed: then the stub answers like a server without any of them and does not record it, so tests of other features keep their exact
 * request lists. Tests of these features stub the requests and see them.
 *
 * @param call method and path
 * @param answers the stubbed answers
 * @returns the silent answer, or undefined
 */
function silentAnswer(
  call: string,
  answers: Readonly<Record<string, StubAnswer>>,
): StubAnswer | undefined {
  if (call === 'GET /api/position-templates' && !(call in answers)) {
    return { status: 200, body: { templates: [] } };
  }
  if (/^GET \/api\/mandates\/[^/]+\/positions\/[^/]+\/template$/.test(call) && !(call in answers)) {
    return { status: 200, body: { proposed: false } };
  }
  if (call === 'GET /api/position-proposals/unseen-count' && !(call in answers)) {
    return { status: 200, body: { unseen: 0 } };
  }
  if (call === 'GET /api/office/position-proposals/count' && !(call in answers)) {
    return { status: 200, body: { open: 0 } };
  }
  if (call === 'GET /api/mandates/reviews/count' && !(call in answers)) {
    return { status: 200, body: { dueItems: 0 } };
  }
  if (call === 'GET /api/office/notices/count' && !(call in answers)) {
    return { status: 200, body: { newItems: 0 } };
  }
  if (call === 'GET /api/mandates/transfers/count' && !(call in answers)) {
    return { status: 200, body: { incoming: 0 } };
  }
  if (call === 'GET /api/questions/count' && !(call in answers)) {
    return { status: 200, body: { unread: 0 } };
  }
  if (call === 'GET /api/office/questions/count' && !(call in answers)) {
    return { status: 200, body: { waiting: 0 } };
  }
  if (call === 'GET /api/mandates/queries' && !(call in answers)) {
    return { status: 200, body: { mandates: [] } };
  }
  if (/^GET \/api\/mandates\/[^/]+\/queries$/.test(call) && !(call in answers)) {
    return { status: 200, body: { queries: [] } };
  }
  if (/^GET \/api\/mandates\/[^/]+\/review$/.test(call) && !(call in answers)) {
    return { status: 200, body: NOT_DUE };
  }
  if (/^GET \/api\/mandates\/[^/]+\/documents$/.test(call) && !(call in answers)) {
    return { status: 200, body: { addable: true, versions: [], documents: [] } };
  }
  const path = call.slice(call.indexOf(' ') + 1);
  if (!path.startsWith('/api/drafts') || call in answers) {
    return undefined;
  }
  if (call === 'GET /api/drafts') {
    return { status: 200, body: { drafts: [] } };
  }
  if (call === 'GET /api/drafts/count') {
    return { status: 200, body: { count: 0, newMandates: 0, open: 0 } };
  }
  if (call === 'PUT /api/drafts') {
    return { status: 200, body: { id: 'TESTDRAFTTESTDRAFTTEST', savedAt: '2026-12-23T10:00:00Z' } };
  }
  return { status: 204 };
}

/**
 * Replaces fetch with a server that answers per `METHOD path`.
 *
 * @param answers answers per `METHOD path`; unknown requests get 404, unstubbed requests of the
 *     drafts, templates, reviews and signed documents are answered silently like a server without them
 * @returns the recorded requests
 */
export function stubServer(answers: Readonly<Record<string, StubAnswer>>): StubRequest[] {
  const requests: StubRequest[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn((url: string, init: RequestInit) => {
      const call = `${init.method ?? 'GET'} ${url}`;
      const silent = silentAnswer(call, answers);
      if (silent !== undefined) {
        return Promise.resolve(
          silent.status === 204
            ? new Response(null, { status: 204 })
            : new Response(JSON.stringify(silent.body), {
                status: silent.status,
                headers: { 'Content-Type': 'application/json' },
              }),
        );
      }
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
 * Holds back the answers of the stubbed server to one request, for tests of what the user does while
 * a request is running. Call it after {@link stubServer}.
 *
 * @param call method and path
 * @returns lets the answers through
 */
export function holdAnswer(call: string): () => void {
  const server = fetch;
  const gate = new EventTarget();
  const released = new Promise<void>((resolve) => {
    gate.addEventListener('open', () => {
      resolve();
    });
  });
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init: RequestInit) => {
      if (`${init.method ?? 'GET'} ${url}` === call) {
        await released;
      }
      return server(url, init);
    }),
  );
  return () => {
    gate.dispatchEvent(new Event('open'));
  };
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
