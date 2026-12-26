/**
 * Test data of the mandate list (028).
 */
import type { StubAnswer } from './session';

/** The list request. */
export const LIST = 'POST /api/mandates/list';

/** Body of the first request of a fresh page. */
export const FIRST_REQUEST = {
  query: null,
  status: 'RUNNING',
  sort: 'MANDATE_NUMBER',
  direction: 'ASC',
  page: 0,
  size: 50,
};

/**
 * A page answer.
 *
 * @param items the lines
 * @param extra other values of the page
 * @returns the answer
 */
export function listPage(
  items: readonly Record<string, unknown>[],
  extra: Record<string, unknown> = {},
): StubAnswer {
  const counts = { totalItems: items.length, totalInStatus: items.length, unreadableItems: 0 };
  return { status: 200, body: { items, page: 0, size: 50, ...counts, ...extra } };
}

/**
 * A line of the list.
 *
 * @param number the mandate number
 * @param extra further fields
 * @returns the line
 */
export function listLine(
  number: number,
  extra: Record<string, unknown> = {},
): Record<string, unknown> {
  return {
    id: `id-${String(number)}`,
    mandateNumber: number,
    policyholderName: `Versicherungsnehmer ${String(number)}`,
    postalCode: '80331',
    city: 'München',
    validFrom: '2026-01-01',
    totalSum: '1234567.50',
    draft: false,
    updatedAt: '2026-12-20T23:30:00Z',
    status: 'ACTIVE',
    terminationEndsOn: null,
    terminationKind: null,
    ...extra,
  };
}
