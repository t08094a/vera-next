/**
 * Requests of the own details of a trusted person (023 contracts/api.md, tag trusted-person).
 * There is no request for the details of another account (FR-005).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** The own details with version and completeness (TrustedPersonDetails). */
export type TrustedPersonDetails = components['schemas']['TrustedPersonDetails'];

/** Body of a change with the version read before (TrustedPersonDetailsInput). */
export type TrustedPersonDetailsInput = components['schemas']['TrustedPersonDetailsInput'];

/** One page of the history (TrustedPersonDetailsHistory). */
export type TrustedPersonDetailsHistory = components['schemas']['TrustedPersonDetailsHistory'];

/** One entry of the history (TrustedPersonDetailsChange). */
export type TrustedPersonDetailsChange = components['schemas']['TrustedPersonDetailsChange'];

/** Path of the own details. */
const DETAILS = '/api/trusted-person/details';

/**
 * Loads the own details.
 *
 * @returns the details; empty with version 0 if none are stored yet
 */
export function getTrustedPersonDetails(): Promise<TrustedPersonDetails> {
  return apiRequest<TrustedPersonDetails>('GET', DETAILS);
}

/**
 * Stores the own details (023 FR-001); a change of the bank account needs a renewed login (FR-006)
 * and fails with `STALE_VERSION` if they were changed in the meantime (FR-010).
 *
 * @param input the details with the version read before
 * @returns the stored details
 */
export function saveTrustedPersonDetails(
  input: TrustedPersonDetailsInput,
): Promise<TrustedPersonDetails> {
  return apiRequest<TrustedPersonDetails>('PUT', DETAILS, input);
}

/**
 * Loads one page of the history, newest first (023 FR-009, FR-011).
 *
 * @param before the time of the oldest entry of the previous page, or `undefined` for the newest
 * @returns at most 100 entries and whether older ones exist
 */
export function getTrustedPersonDetailsHistory(
  before?: string,
): Promise<TrustedPersonDetailsHistory> {
  const query = before === undefined ? '' : `?before=${encodeURIComponent(before)}`;
  return apiRequest<TrustedPersonDetailsHistory>('GET', `${DETAILS}/history${query}`);
}
