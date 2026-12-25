/**
 * Search for insurance positions (026 contracts/api.md). The term goes in the body of a POST, never
 * in an address, and nothing is kept in the browser (FR-016).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { RESTORE_PROBLEMS } from '../mandates/restoreProblem';

/** A found position (PositionSearchHit). */
export type PositionHit = components['schemas']['PositionSearchHit'];

/** Result of a search (PositionSearchResult). */
export type PositionSearchResult = components['schemas']['PositionSearchResult'];

/** Where is searched: all own mandates or the opened state of one (FR-001). */
export type SearchArea =
  | { readonly kind: 'all' }
  | {
      readonly kind: 'mandate';
      /** The opened mandate. */
      readonly mandateId: string;
      /** The opened closed version; missing on the mandate page. */
      readonly versionNumber?: number;
      /** Whether the mandate page shows an open version. */
      readonly draft: boolean;
      /** Whether there are versions older than the opened state. */
      readonly hasEarlierVersions: boolean;
    };

/** A search as entered. */
export interface SearchInput {
  /** The term without outer spaces. */
  readonly query: string;
  /** Where to search. */
  readonly area: SearchArea;
  /** Whether archived mandates are searched too; only in all mandates. */
  readonly includeArchived: boolean;
  /** Whether older closed versions are searched too. */
  readonly includeEarlierVersions: boolean;
}

/** Fewest characters of a term (FR-005). */
const MIN_LENGTH = 2;

/** Most characters of a term (FR-005). */
export const MAX_LENGTH = 100;

/** Messages of a refused term by code of the server. */
const QUERY_PROBLEMS: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte mindestens 2 Zeichen eingeben.',
  TOO_SHORT: 'Bitte mindestens 2 Zeichen eingeben.',
  TOO_LONG: 'Bitte höchstens 100 Zeichen eingeben.',
  INVALID_CHARACTERS: 'Bitte Buchstaben oder Ziffern eingeben.',
};

/** Messages of failed searches by problem code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Suchen in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
  NOT_FOUND: 'Dieses Mandat oder diese Version gibt es nicht mehr.',
};

/**
 * Checks a term like the server, to show the reason at the field.
 *
 * @param query the term without outer spaces
 * @returns the message, or undefined if it can be searched
 */
export function queryProblem(query: string): string | undefined {
  const length = Array.from(query).length;
  if (length < MIN_LENGTH) {
    return QUERY_PROBLEMS.TOO_SHORT;
  }
  if (length > MAX_LENGTH) {
    return QUERY_PROBLEMS.TOO_LONG;
  }
  return /[\p{L}\p{N}]/u.test(query) ? undefined : QUERY_PROBLEMS.INVALID_CHARACTERS;
}

/**
 * Searches positions.
 *
 * @param input the search
 * @returns the hits
 */
export function searchPositions(input: SearchInput): Promise<PositionSearchResult> {
  const { area } = input;
  return apiRequest('POST', '/api/mandates/position-search', {
    query: input.query,
    mandateId: area.kind === 'mandate' ? area.mandateId : null,
    versionNumber: area.kind === 'mandate' ? (area.versionNumber ?? null) : null,
    includeArchived: area.kind === 'all' && input.includeArchived,
    includeEarlierVersions: input.includeEarlierVersions,
  });
}

/**
 * The message of a failed search; never repeats the term.
 *
 * @param error the error
 * @returns the message
 */
export function searchProblem(error: unknown): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors.find((entry) => entry.field === 'query');
    const text = field === undefined ? PROBLEMS[error.code] : QUERY_PROBLEMS[field.code];
    if (text !== undefined) {
      return text;
    }
  }
  return 'Die Suche ist gerade nicht möglich. Bitte später erneut versuchen.';
}
