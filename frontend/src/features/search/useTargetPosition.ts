/**
 * Jump to a position named in the fragment of the address (026 FR-011, research R8), for example
 * `#position-<id>`. The ID is random, so the address holds no data of the mandate (001 FR-057).
 */
import { useEffect, useState } from 'react';
import { useLocation } from 'react-router';

/** The fragment of a position: 128 random bits in Base64url. */
const FRAGMENT = /^#position-([A-Za-z0-9_-]{22})$/;

/** The position the page was opened for. */
export interface TargetPosition {
  /** Its ID, if the address names one that the page shows. */
  readonly id: string | undefined;
  /** Whether the address names a position that the shown state does not have. */
  readonly missing: boolean;
  /** Changes with every opened hit, also of the same position; a filter must not hide it (029). */
  readonly key: string;
}

/**
 * The element ID of a position.
 *
 * @param positionId the position
 * @returns the element ID
 */
export function positionElementId(positionId: string): string {
  return `position-${positionId}`;
}

/**
 * Scrolls to the named position once the page is loaded, and again whenever its hit is opened
 * again; the focus follows, so keyboard and screen reader go on from there.
 *
 * @param positionIds the shown positions, or undefined while the page is loading
 * @returns the position to mark, or that it is missing
 */
export function useTargetPosition(positionIds: readonly string[] | undefined): TargetPosition {
  const { hash, key } = useLocation();
  const named = FRAGMENT.exec(hash)?.[1];
  const id = named !== undefined && positionIds?.includes(named) === true ? named : undefined;
  const [seen, setSeen] = useState<string | undefined>(undefined);
  if (id !== undefined && seen !== key) {
    // Removing the position afterwards must not look like a stale hit.
    setSeen(key);
  }

  useEffect(() => {
    const element = id === undefined ? null : document.getElementById(positionElementId(id));
    if (element !== null) {
      element.scrollIntoView({ block: 'start' });
      element.focus({ preventScroll: true });
    }
  }, [id, key]);

  return {
    id,
    key,
    missing: named !== undefined && positionIds !== undefined && id === undefined && seen !== key,
  };
}
