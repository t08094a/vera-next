/**
 * What the filters of the positions (029) and of the mandates (028) have in common: when a term
 * takes effect and which terms cannot filter.
 */
import { queryProblem } from './searchApi';
import { words } from './searchText';

/** Time from the last input until the list follows (028 FR-004, 029 FR-004). */
export const FILTER_DELAY_MS = 300;

/** Message of a term without comparable word or with invisible characters (029 FR-003). */
const INVALID = 'Bitte Buchstaben oder Ziffern eingeben.';

/**
 * Why a term cannot filter.
 *
 * @param term the term without outer spaces
 * @returns the message; undefined for an empty or valid term
 */
export function filterProblem(term: string): string | undefined {
  if (term === '') {
    return undefined;
  }
  const refused = queryProblem(term);
  if (refused !== undefined) {
    return refused;
  }
  // The characters that the server refuses, for example invisible ones from a pasted text.
  return /[\p{C}\p{Zl}\p{Zp}]/u.test(term) || words(term).length === 0 ? INVALID : undefined;
}
