/**
 * Whether the logged in trusted person has stored her name and phone (023 FR-007, FR-012). Without
 * them she can neither create mandates nor close versions; the frame of every page shows a notice,
 * and the pages of creating and closing explain it before sending. The server checks it in any
 * case; the frontend only explains.
 */
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem } from '../../shared/api/client';
import { getTrustedPersonDetails } from './settingsApi';

/** What the pages know about the own details. */
export interface TrustedPersonState {
  /**
   * Whether name and phone are stored and readable; `undefined` while loading, for other roles or
   * if the details could not be loaded (then the server decides).
   */
  readonly complete: boolean | undefined;
  /** Whether the stored details cannot be read (023 FR-011); then `complete` is `false`. */
  readonly unreadable: boolean;
  /** Loads the state again, for example after saving the details. */
  readonly refresh: () => Promise<void>;
}

/**
 * Refreshes nothing; outside of the provider.
 *
 * @returns a resolved promise
 */
function refreshNothing(): Promise<void> {
  return Promise.resolve();
}

/** The state outside of the provider: unknown, no notice. */
const UNKNOWN: TrustedPersonState = {
  complete: undefined,
  unreadable: false,
  refresh: refreshNothing,
};

/** The context. */
const TrustedPersonContext = createContext<TrustedPersonState>(UNKNOWN);

/** An answer of the server, bound to the account it belongs to. */
interface Loaded {
  /** The user name of the session the answer belongs to. */
  readonly account: string;
  /** Whether name and phone are stored and readable. */
  readonly complete: boolean;
  /** Whether the details cannot be read. */
  readonly unreadable: boolean;
}

/**
 * Provides the completeness of the own details to the pages.
 *
 * @param props the children
 * @param props.children the application
 * @returns the provider
 */
export function TrustedPersonProvider({
  children,
}: {
  readonly children: ReactNode;
}): React.JSX.Element {
  const { state } = useSession();
  const account =
    state?.step === 'AUTHENTICATED' && (state.roles?.includes('TRUSTED_PERSON') ?? false)
      ? (state.username ?? '')
      : undefined;
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const [reloads, setReloads] = useState(0);

  useEffect(() => {
    if (account === undefined) {
      return;
    }
    let active = true;
    getTrustedPersonDetails().then(
      (details) => {
        if (active) {
          setLoaded({ account, complete: details.complete, unreadable: false });
        }
      },
      (error: unknown) => {
        if (!active) {
          return;
        }
        if (error instanceof ApiProblem && error.code === 'DETAILS_UNREADABLE') {
          setLoaded({ account, complete: false, unreadable: true });
        } else {
          // Not loaded (network, server): no notice and no lock here; the server decides.
          setLoaded(undefined);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [account, reloads]);

  const refresh = useCallback((): Promise<void> => {
    setReloads((count) => count + 1);
    return Promise.resolve();
  }, []);

  // An answer for another account (after a change of login without reload) counts as unknown.
  const current = account !== undefined && loaded?.account === account ? loaded : undefined;
  const value = useMemo(
    () => ({
      complete: current?.complete,
      unreadable: current?.unreadable ?? false,
      refresh,
    }),
    [current, refresh],
  );
  return <TrustedPersonContext.Provider value={value}>{children}</TrustedPersonContext.Provider>;
}

/**
 * Returns what the pages know about the own details.
 *
 * @returns the state; unknown outside of the provider
 */
export function useTrustedPerson(): TrustedPersonState {
  return useContext(TrustedPersonContext);
}

/** Text of the notice while name or phone are missing (contracts/ui.md). */
export const DETAILS_MISSING =
  'Bitte tragen Sie Ihren Namen und Ihre Telefonnummer in den Einstellungen ein. Bis dahin können Sie keine Mandate anlegen und keine Versionen abschließen.';

/** Text of the notice while the stored details cannot be read (023 FR-011). */
export const DETAILS_UNREADABLE =
  'Ihre Angaben können nicht gelesen werden, bitte wenden Sie sich an den Administrator. Bis dahin können Sie keine Mandate anlegen und keine Versionen abschließen.';
