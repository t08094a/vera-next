/**
 * Item of the main menu (031 FR-006, contracts/ui.md „Kopfzeile“). It is the current one on every page
 * below its area, also where the link itself leads to one of those pages, as „Verwaltung“ does.
 */
import type { ReactNode } from 'react';
import { useMatch } from 'react-router';
import { LockableLink } from '../shared/ui/PageLock';

/** Properties of {@link MenuLink}. */
export interface MenuLinkProps {
  /** Page the link opens. */
  readonly to: string;
  /** Path above all pages of the item; without it the page itself. */
  readonly area?: string;
  /** Whether the item is the current one, if its path does not tell. */
  readonly current?: boolean;
  /** Text of the item. */
  readonly children: ReactNode;
}

/**
 * The menu item.
 *
 * @param props the properties
 * @param props.to page the link opens
 * @param props.area path above all pages of the item
 * @param props.current whether the item is the current one, if its path does not tell
 * @param props.children text of the item
 * @returns the link, marked as current for screen readers too
 */
export function MenuLink({ to, area = to, current, children }: MenuLinkProps): React.JSX.Element {
  const below = useMatch(`${area}/*`) !== null;
  return (
    <LockableLink to={to} aria-current={(current ?? below) ? 'page' : undefined}>
      {children}
    </LockableLink>
  );
}
