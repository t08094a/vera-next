/**
 * Public details of the organisation that runs this instance (006 FR-009, contracts/ui.md).
 *
 * The details come from `GET /api/organisation`, which needs no login. They are loaded once when
 * the application starts and again after an administrator created or changed them. Nothing is
 * stored in the browser.
 */
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import type { components } from '../shared/api/schema';
import { apiRequest } from '../shared/api/client';

/** Public details of the organisation (PublicOrganisation). */
export type PublicOrganisation = components['schemas']['PublicOrganisation'];

/** What the organisation context offers to pages. */
export interface OrganisationState {
  /**
   * The organisation; `null` if none is created yet, `undefined` while it is loading or could not
   * be loaded.
   */
  readonly organisation: PublicOrganisation | null | undefined;
  /** Loads the details again, for example after a change. */
  readonly reload: () => Promise<void>;
}

/**
 * Nothing to reload outside of {@link OrganisationProvider}.
 *
 * @returns a resolved promise
 */
function reloadNothing(): Promise<void> {
  return Promise.resolve();
}

/** Default outside of {@link OrganisationProvider}: unknown, so nothing is shown. */
const UNKNOWN: OrganisationState = { organisation: undefined, reload: reloadNothing };

/** The context. */
const OrganisationContext = createContext<OrganisationState>(UNKNOWN);

/**
 * Loads the public details of the organisation.
 *
 * @returns the organisation, or `null` if none is created yet (204)
 */
export async function loadOrganisation(): Promise<PublicOrganisation | null> {
  const loaded = await apiRequest<PublicOrganisation | undefined>('GET', '/api/organisation');
  return loaded ?? null;
}

/**
 * Provides the public details of the organisation to all pages.
 *
 * @param props the children
 * @param props.children the application
 * @returns the provider
 */
export function OrganisationProvider({
  children,
}: {
  readonly children: ReactNode;
}): React.JSX.Element {
  const [organisation, setOrganisation] = useState<PublicOrganisation | null | undefined>(
    undefined,
  );

  const reload = useCallback(async (): Promise<void> => {
    try {
      setOrganisation(await loadOrganisation());
    } catch {
      // The details are a hint only; pages work without them.
    }
  }, []);

  useEffect(() => {
    let active = true;
    loadOrganisation().then(
      (loaded) => {
        if (active) {
          setOrganisation(loaded);
        }
      },
      () => {
        // The details are a hint only; pages work without them.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  const value = useMemo(() => ({ organisation, reload }), [organisation, reload]);
  return <OrganisationContext.Provider value={value}>{children}</OrganisationContext.Provider>;
}

/**
 * Returns the organisation of the surrounding {@link OrganisationProvider}; outside of it the
 * organisation is unknown.
 *
 * @returns the organisation state
 */
export function useOrganisation(): OrganisationState {
  return useContext(OrganisationContext);
}

/** Name of the application in the header and the window title. */
export const APPLICATION_NAME = 'VERA next';

/** A SHA-256 as the server sends it for the program logo. */
const CHECKSUM = /^[0-9a-f]{64}$/;

/**
 * The address of the program logo (022 FR-007); the checksum makes a new logo a new address. Only
 * ever used as source of an image, never inserted as markup.
 *
 * @param organisation the organisation, if known
 * @returns the address, or `undefined` without logo
 */
export function programLogoUrl(
  organisation: PublicOrganisation | null | undefined,
): string | undefined {
  const checksum = organisation?.programLogo;
  return checksum !== undefined && CHECKSUM.test(checksum)
    ? `/api/organisation/logo?v=${checksum}`
    : undefined;
}

/**
 * Title of the application with the short name of the organisation (006 US2).
 *
 * @param organisation the organisation, if known
 * @returns „VERA next – Kurzname“, or „VERA next“ without an organisation
 */
export function applicationTitle(organisation: PublicOrganisation | null | undefined): string {
  return organisation === null || organisation === undefined
    ? APPLICATION_NAME
    : `${APPLICATION_NAME} – ${organisation.shortName}`;
}
