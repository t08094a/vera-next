/**
 * Tests of the list of the mandates whose insured sums are to be reviewed and of the notice above
 * the mandate list (040 US1, FR-004; contracts/ui.md).
 */
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { DueReview } from './sumReviewApi';
import { SumReviewListPage } from './SumReviewListPage';
import { SumReviewNotice } from './SumReviewNotice';

/** The first page of the list. */
const FIRST = 'GET /api/mandates/reviews?page=0';

/** The number of due mandates. */
const COUNT = 'GET /api/mandates/reviews/count';

/** Session of a trusted person. */
const SESSION: Readonly<Record<string, StubAnswer>> = {
  'GET /api/auth/session': {
    status: 200,
    body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
  },
};

/**
 * A due mandate.
 *
 * @param number the mandate number
 * @param extra fields to change
 * @returns the entry
 */
function due(number: number, extra: Partial<DueReview> = {}): DueReview {
  return {
    mandateId: `id-${String(number)}`,
    mandateNumber: number,
    policyholderName: `Versicherungsnehmer ${String(number)}`,
    lastReviewedOn: '2023-12-01',
    openVersion: null,
    reasons: { overdueAfterYears: 3, harvestValue: null },
    ...extra,
  };
}

/**
 * An answer of the list.
 *
 * @param items the entries
 * @param extra other values of the page
 * @returns the answer
 */
function page(items: readonly DueReview[], extra: Record<string, unknown> = {}): StubAnswer {
  return {
    status: 200,
    body: { items, page: 0, size: 50, totalItems: items.length, unreadableItems: 0, ...extra },
  };
}

/**
 * Shows the page.
 *
 * @param answers the answers of the server
 * @returns the recorded requests
 */
async function show(answers: Readonly<Record<string, StubAnswer>>): Promise<StubRequest[]> {
  const requests = stubServer({ ...SESSION, ...answers });
  await renderPage(<SumReviewListPage />, 'Zur Überprüfung fällig');
  return requests;
}

describe('SumReviewListPage (040 US1)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Mandat, letzte Überprüfung, Gründe und Version in Bearbeitung', async () => {
    await show({
      [FIRST]: page([
        due(30012),
        due(30013, {
          openVersion: 4,
          reasons: {
            overdueAfterYears: null,
            harvestValue: { deviationPercent: -30, pricesBefore: '2024-01', pricesNow: '2026-12' },
          },
        }),
      ]),
    });

    const [, first, second] = await screen.findAllByRole('row');
    expect(screen.getByRole('link', { name: '30012' })).toHaveAttribute(
      'href',
      '/mandate/id-30012',
    );
    expect(first).toHaveTextContent('01.12.2023');
    expect(first).toHaveTextContent('Letzte Überprüfung vor mindestens 3 Jahren');
    expect(second).toHaveTextContent('rund 30 % niedriger');
    expect(second).toHaveTextContent('Version 4');
    expect(screen.getByText(/LfL-Preistelegramm/)).toBeVisible();
    expect(screen.queryByRole('navigation', { name: 'Seiten' })).toBeNull();
  });

  it('sagt, dass nichts fällig ist', async () => {
    await show({ [FIRST]: page([]) });

    expect(
      await screen.findByText('Zurzeit ist kein Mandat zur Überprüfung fällig.'),
    ).toBeVisible();
    expect(screen.queryByText(/LfL-Preistelegramm/)).toBeNull();
  });

  it.each([
    [1, '1 Mandat konnte nicht gelesen werden und fehlt hier.'],
    [2, '2 Mandate konnten nicht gelesen werden und fehlen hier.'],
  ])('nennt %i nicht lesbare Mandate und nie eine leere Liste', async (unreadable, text) => {
    await show({ [FIRST]: page([], { unreadableItems: unreadable }) });

    expect(await screen.findByText(text)).toBeVisible();
    expect(screen.queryByText(/kein Mandat/)).toBeNull();
  });

  it('blättert ab 51 Einträgen', async () => {
    const requests = await show({
      [FIRST]: page([due(30012)], { totalItems: 51 }),
      'GET /api/mandates/reviews?page=1': page([due(30099)], { page: 1, totalItems: 51 }),
    });

    await userEvent.click(await screen.findByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByRole('link', { name: '30099' })).toBeVisible();
    expect(screen.getByText('Seite 2 von 2')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Vorherige Seite' }));
    expect(await screen.findByRole('link', { name: '30012' })).toBeVisible();
    expect(requests.filter((r) => r.call === FIRST)).toHaveLength(2);
  });

  it.each([
    ['NOT_FOUND', 'Die fälligen Mandate konnten nicht geladen werden.'],
    [
      'USAGE_LIMIT_EXCEEDED',
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    ],
  ])('meldet einen Ladefehler (%s) und versucht es erneut', async (code, text) => {
    const answers: Record<string, StubAnswer> = {
      ...SESSION,
      [FIRST]: { status: 429, body: { status: 429, code } },
    };
    stubServer(answers);
    await renderPage(<SumReviewListPage />, 'Zur Überprüfung fällig');
    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(screen.queryByText(/kein Mandat/)).toBeNull();
    answers[FIRST] = page([due(30012)]);

    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByRole('link', { name: '30012' })).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
  });
});

describe('SumReviewNotice (040 FR-005)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it.each([
    [0, 'Zur Überprüfung fällig', 'Zur Überprüfung fällig'],
    [1, '1 Mandat ist zur Überprüfung der Versicherungssummen fällig.', 'Fällige Mandate ansehen'],
    [
      3,
      '3 Mandate sind zur Überprüfung der Versicherungssummen fällig.',
      'Fällige Mandate ansehen',
    ],
  ])('zeigt bei %i fälligen Mandaten den Weg zur Liste', async (dueItems, text, link) => {
    stubServer({ ...SESSION, [COUNT]: { status: 200, body: { dueItems } } });
    await renderPage(
      <>
        <h1>Mandate</h1>
        <SumReviewNotice />
      </>,
      'Mandate',
    );

    const way = await screen.findByRole('link', { name: link });
    expect(way).toHaveAttribute('href', '/mandate/ueberpruefung');
    expect(way.parentElement).toHaveTextContent(text);
  });

  it('meldet, wenn die Zahl nicht geladen werden konnte', async () => {
    stubServer({ ...SESSION, [COUNT]: { status: 500 } });
    await renderPage(
      <>
        <h1>Mandate</h1>
        <SumReviewNotice />
      </>,
      'Mandate',
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Zahl der zur Überprüfung fälligen Mandate konnte nicht geladen werden.',
    );
    expect(screen.getByRole('link', { name: 'Fällige Mandate ansehen' })).toBeVisible();
  });
});
