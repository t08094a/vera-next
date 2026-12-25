/**
 * State of the search for positions (026 FR-012, research R7): term, options and hits live only in
 * the memory of the page, so they stay while the user goes from hit to hit and are gone after a
 * reload, a logout or the end of the session (FR-016).
 */
import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import { matchPath, useLocation } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import {
  searchPositions,
  searchProblem,
  type PositionSearchResult,
  type SearchInput,
} from './searchApi';

/** The current search with its result, once there is one. */
export interface CurrentSearch {
  /** Distinguishes searches, so a late answer never replaces a newer one. */
  readonly id: string;
  /** The search as entered. */
  readonly input: SearchInput;
  /** The hits; missing while the search runs or after a failure. */
  readonly result?: PositionSearchResult;
  /** Message of a failure. */
  readonly failure?: string;
}

/** The search as the pages use it. */
export interface PositionSearch {
  /** The current search, if any. */
  readonly current: CurrentSearch | undefined;
  /** Starts a search; it replaces the current one. */
  readonly start: (input: SearchInput) => void;
  /** Ends the search and removes its hits. */
  readonly close: () => void;
}

/** The context; `undefined` outside of the provider. */
const PositionSearchContext = createContext<PositionSearch | undefined>(undefined);

/**
 * Tells whether a search may still be shown on a page (contracts/ui.md: Lebensdauer): the search
 * over all mandates under `/mandate`, that in one mandate only on the pages of this mandate.
 *
 * @param input the search
 * @param pathname the path of the page
 * @returns true if it stays
 */
export function staysOn(input: SearchInput, pathname: string): boolean {
  if (input.area.kind === 'all') {
    return matchPath('/mandate/*', pathname) !== null;
  }
  return matchPath('/mandate/:id/*', pathname)?.params.id === input.area.mandateId;
}

/**
 * Provides the search to the pages of the mandates.
 *
 * @param props the properties
 * @param props.enabled whether a trusted person is logged in; otherwise there is never a search
 * @param props.children the pages
 * @returns the provider
 */
export function PositionSearchProvider({
  enabled,
  children,
}: {
  readonly enabled: boolean;
  readonly children: ReactNode;
}): React.JSX.Element {
  const { pathname } = useLocation();
  const [current, setCurrent] = useState<CurrentSearch | undefined>(undefined);
  if (current !== undefined && (!enabled || !staysOn(current.input, pathname))) {
    // Removed for good, so going back does not show the hits again.
    setCurrent(undefined);
  }

  const start = useCallback((input: SearchInput): void => {
    const id = crypto.randomUUID();
    setCurrent({ id, input });
    /**
     * Adds the outcome, unless the search was closed or replaced meanwhile.
     *
     * @param outcome the result or failure
     */
    const finish = (outcome: Pick<CurrentSearch, 'result' | 'failure'>): void => {
      setCurrent((now) => (now?.id === id ? { ...now, ...outcome } : now));
    };
    searchPositions(input).then(
      (result) => {
        finish({ result });
      },
      (error: unknown) => {
        if (!(error instanceof SessionEndedError)) {
          finish({ failure: searchProblem(error) });
        }
      },
    );
  }, []);

  const close = useCallback((): void => {
    setCurrent(undefined);
  }, []);

  const value = useMemo(() => ({ current, start, close }), [current, start, close]);
  return <PositionSearchContext.Provider value={value}>{children}</PositionSearchContext.Provider>;
}

/**
 * The search of the surrounding provider.
 *
 * @returns the search, or undefined outside of the application frame
 */
export function usePositionSearch(): PositionSearch | undefined {
  return useContext(PositionSearchContext);
}
