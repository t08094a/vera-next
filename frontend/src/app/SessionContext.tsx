/**
 * Login state of the browser session (contracts/ui.md: Sitzung und Datenschutz).
 *
 * The state comes only from `GET /api/auth/session`; the frontend never decides about access
 * itself. Logging out discards all state with a full navigation to the login page. The
 * inactivity check follows in tasks.md T054.
 */
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import type { components } from '../shared/api/schema';
import { apiRequest, navigation, SessionEndedError } from '../shared/api/client';

/** Login state as defined by the contract. */
export type AuthState = components['schemas']['AuthState'];

/** What the session context offers to pages. */
export interface Session {
  /** Current state, or `undefined` while it is being loaded. */
  readonly state: AuthState | undefined;
  /** Loads the state again, for example after a login step. */
  readonly refresh: () => Promise<void>;
  /** Ends the session on the server and opens the login page. */
  readonly logout: () => Promise<void>;
}

/** The context; `undefined` outside of {@link SessionProvider}. */
const SessionContext = createContext<Session | undefined>(undefined);

/**
 * Provides the session state to all pages.
 *
 * @param props the children
 * @param props.children the application
 * @returns the provider
 */
export function SessionProvider({ children }: { readonly children: ReactNode }): React.JSX.Element {
  const [state, setState] = useState<AuthState | undefined>(undefined);

  const refresh = useCallback(async (): Promise<void> => {
    setState(await apiRequest<AuthState>('GET', '/api/auth/session'));
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await apiRequest('POST', '/api/auth/logout');
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        console.error('Logout failed; leaving the page anyway');
      }
    }
    setState(undefined);
    navigation.toLogin();
  }, []);

  useEffect(() => {
    let active = true;
    apiRequest<AuthState>('GET', '/api/auth/session').then(
      (loaded) => {
        if (active) {
          setState(loaded);
        }
      },
      () => {
        if (active) {
          setState({ step: 'ANONYMOUS' });
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  const session = useMemo(() => ({ state, refresh, logout }), [state, refresh, logout]);
  return <SessionContext.Provider value={session}>{children}</SessionContext.Provider>;
}

/**
 * Returns the session of the surrounding {@link SessionProvider}.
 *
 * @returns the session
 * @throws {Error} if used outside the provider
 */
export function useSession(): Session {
  const session = useContext(SessionContext);
  if (session === undefined) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return session;
}
