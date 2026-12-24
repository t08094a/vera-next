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
import { SessionExpiryWarning } from './SessionExpiryWarning';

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
  /**
   * Code of a refused login after both factors (003 research R8), shown on the login page; only
   * in memory.
   */
  readonly refusal: string | undefined;
  /** Remembers or clears the refusal of a login. */
  readonly setRefusal: (code: string | undefined) => void;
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
  const [refusal, setRefusal] = useState<string | undefined>(undefined);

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

  const step = state?.step;
  useEffect(() => (watchesInactivity(step) ? watchInactivity() : undefined), [step]);

  const session = useMemo(
    () => ({ state, refresh, logout, refusal, setRefusal }),
    [state, refresh, logout, refusal],
  );
  return (
    <SessionContext.Provider value={session}>
      {children}
      {watchesInactivity(step) && <SessionExpiryWarning sessionEndsAt={state?.sessionEndsAt} />}
    </SessionContext.Provider>
  );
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

/**
 * Tells whether the inactivity limit applies: in every step with a server session, also during an
 * account creation or a reset of the own access (FR-004; 003 FR-013).
 *
 * @param step the login step, or `undefined` while it is being loaded
 * @returns true unless the state is loading or anonymous
 */
export function watchesInactivity(step: AuthState['step'] | undefined): boolean {
  return step !== undefined && step !== 'ANONYMOUS';
}

/** Inactivity limit of FR-004. */
export const INACTIVITY_MS = 15 * 60 * 1000;

/** At most one keep-alive request per minute (contracts/ui.md). */
const KEEP_ALIVE_MS = 60 * 1000;

/** How often the inactivity limit is checked. */
export const CHECK_MS = 15 * 1000;

/**
 * Time of the last request that kept the server session alive, shared with the warning before the
 * end of the session (025 FR-013, research R6); only in memory.
 */
export const sessionActivity = { lastRequest: Date.now() };

/**
 * Keeps the server session alive now, for „Sitzung verlängern“ (025 FR-013).
 *
 * @returns when the request is done
 */
export async function extendSession(): Promise<void> {
  sessionActivity.lastRequest = Date.now();
  await apiRequest('GET', '/api/auth/session').catch(() => undefined);
}

/**
 * When the session ends in the browser: one check interval before the end by inactivity, or before
 * the hard end 8 hours after the login, whichever comes first.
 *
 * @param sessionEndsAt the hard end of the AuthState, if known
 * @returns time in milliseconds and whether it is the hard end
 */
export function sessionEnd(sessionEndsAt: string | null | undefined): {
  readonly at: number;
  readonly hard: boolean;
} {
  const inactivity = sessionActivity.lastRequest + INACTIVITY_MS - CHECK_MS;
  const hard =
    sessionEndsAt === null || sessionEndsAt === undefined
      ? Number.POSITIVE_INFINITY
      : Date.parse(sessionEndsAt) - CHECK_MS;
  return hard <= inactivity ? { at: hard, hard: true } : { at: inactivity, hard: false };
}

/** User inputs that count as activity (FR-004: inputs without saving count). */
const ACTIVITY_EVENTS = ['keydown', 'pointerdown', 'input', 'wheel', 'touchstart'] as const;

/**
 * Keeps the session alive while the user works and leaves the application once the server session
 * ends. Without input no request is sent, so the server session ends after 15 minutes. The server
 * counts from the last request it received, which may lie up to a minute before the last input;
 * so the browser counts from the last request too and leaves one check interval early, so it
 * never shows content after the server session has ended (FR-004, FR-032).
 *
 * @returns a function that stops watching
 */
export function watchInactivity(): () => void {
  sessionActivity.lastRequest = Date.now();

  /** Keeps the server session alive at most once a minute while the user works. */
  function onActivity(): void {
    const now = Date.now();
    if (now - sessionActivity.lastRequest >= KEEP_ALIVE_MS) {
      sessionActivity.lastRequest = now;
      apiRequest('GET', '/api/auth/session').catch(() => undefined);
    }
  }

  for (const type of ACTIVITY_EVENTS) {
    window.addEventListener(type, onActivity, { passive: true });
  }
  const timer = window.setInterval(() => {
    if (Date.now() - sessionActivity.lastRequest >= INACTIVITY_MS - CHECK_MS) {
      window.clearInterval(timer);
      navigation.toLogin(true);
    }
  }, CHECK_MS);
  return () => {
    window.clearInterval(timer);
    for (const type of ACTIVITY_EVENTS) {
      window.removeEventListener(type, onActivity);
    }
  };
}
