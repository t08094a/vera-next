/**
 * An invented account with an invented mandate list (031 tasks.md T029 to T033), so the length of the
 * list, the names and the states do not depend on other tests. Filtering, sorting and rights with real
 * mandates are covered by us3 and us46.
 */
import type { Page } from '@playwright/test';

/** A line of the list, as the API delivers it. */
export type ListLine = Readonly<Record<string, unknown>>;

/** What the invented account shows. */
export interface ListOptions {
  /** The mandates; without them forty lines. */
  readonly lines?: readonly ListLine[];
  /** The roles of the account. */
  readonly roles?: readonly string[];
}

/** The requests of the page that open a mandate; each one would be logged as an access. */
export type Openings = readonly string[];

/**
 * Invents a line.
 *
 * @param index its place, from 0
 * @param extra other values
 * @returns the line
 */
export function listLine(index: number, extra: ListLine = {}): ListLine {
  const states: readonly ListLine[] = [
    {},
    { terminationKind: 'ORDINARY', terminationEndsOn: '2026-12-31' },
    { status: 'ARCHIVED' },
  ];
  return {
    id: `00000000-0000-4000-8000-${String(index).padStart(12, '0')}`,
    mandateNumber: 10000 + index,
    policyholderName: `Musterhof ${String(index + 1)}`,
    postalCode: '12345',
    city: 'Musterstadt',
    validFrom: '2026-01-01',
    totalSum: `${String(1000 * 3 ** (index % 8))}.50`,
    draft: index % 5 === 0,
    updatedAt: '2026-12-20T10:00:00Z',
    status: 'ACTIVE',
    terminationKind: null,
    terminationEndsOn: null,
    ...states[index % states.length],
    ...extra,
  };
}

/**
 * Shows the list of an invented account that is logged in. The answer to the list filters by name
 * and turns around with the direction, so both can be seen.
 *
 * @param page the page, before it is opened
 * @param options what the account shows
 * @returns the requests that opened a mandate; the list grows while the test runs
 */
export async function showMandateList(page: Page, options: ListOptions = {}): Promise<Openings> {
  const {
    lines = Array.from({ length: 40 }, (_, index) => listLine(index)),
    roles = ['TRUSTED_PERSON'],
  } = options;
  const openings: string[] = [];
  page.on('request', (request) => {
    const { pathname } = new URL(request.url());
    if (/^\/api\/mandates\/[0-9a-f]{8}-/.test(pathname)) {
      openings.push(pathname);
    }
  });
  // Whatever the page also asks for has nothing to say.
  await page.route(
    ({ pathname }) => pathname.startsWith('/api/'),
    (route) => route.fulfill({ status: 404, json: {} }),
  );
  await page.route('**/api/drafts', (route) => route.fulfill({ json: [] }));
  await page.route('**/api/mandates/reviews/count', (route) =>
    route.fulfill({ json: { dueItems: 0 } }),
  );
  await page.route('**/api/mandates/queries', (route) => route.fulfill({ json: { mandates: [] } }));
  await page.route('**/api/mandates/transfers/count', (route) =>
    route.fulfill({ json: { incoming: 0 } }),
  );
  await page.route('**/api/questions/count', (route) => route.fulfill({ json: { unread: 0 } }));
  await page.route('**/api/auth/session', (route) =>
    route.fulfill({
      json: {
        step: 'AUTHENTICATED',
        username: 'vp-abcdefgh',
        roles,
        previousLogin: { at: '2026-12-20T10:00:00Z', failedAttemptsSince: 0 },
      },
    }),
  );
  await page.route('**/api/mandates/list', (route) => {
    const { query, direction } = route.request().postDataJSON() as {
      query: string | null;
      direction: string;
    };
    const term = (query ?? '').toLowerCase();
    const items = lines.filter((line) =>
      String(line.policyholderName).toLowerCase().includes(term),
    );
    return route.fulfill({
      json: {
        items: direction === 'DESC' ? items.toReversed() : items,
        page: 0,
        size: 50,
        totalItems: items.length,
        totalInStatus: lines.length,
        unreadableItems: 0,
      },
    });
  });
  return openings;
}
