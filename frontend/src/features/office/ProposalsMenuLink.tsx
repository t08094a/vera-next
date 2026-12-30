/**
 * Menu item „Vorschläge“ with the number of open proposals (048 FR-012; contracts/ui.md: „Menü“);
 * the number is read again on every change of the page and after a decision.
 */
import { useEffect, useState } from 'react';
import { useLocation } from 'react-router';
import { MenuLink } from '../../app/MenuLink';
import { countOpenProposals, PROPOSALS_CHANGED_EVENT } from './proposalsApi';

/** Pages of those who decide; they lie below the pages of the office, but belong to this item. */
const PAGES: readonly string[] = [
  '/geschaeftsstelle/vorschlaege',
  '/geschaeftsstelle/sonstige-positionen',
];

/**
 * Tells whether a page belongs to the menu item „Vorschläge“.
 *
 * @param pathname the path of the page
 * @returns true for the proposals and the evaluation
 */
export function isDecisionPage(pathname: string): boolean {
  return PAGES.includes(pathname);
}

/**
 * The menu item.
 *
 * @returns the link
 */
export function ProposalsMenuLink(): React.JSX.Element {
  const { pathname } = useLocation();
  const [count, setCount] = useState(0);

  useEffect(() => {
    let latest = 0;

    /** Reads the number; only the newest request counts. */
    function read(): void {
      latest += 1;
      const own = latest;
      countOpenProposals().then(
        (open) => {
          if (own === latest) {
            setCount(open);
          }
        },
        () => undefined,
      );
    }
    read();
    window.addEventListener(PROPOSALS_CHANGED_EVENT, read);
    return () => {
      latest = -1;
      window.removeEventListener(PROPOSALS_CHANGED_EVENT, read);
    };
  }, [pathname]);

  return (
    <MenuLink to="/geschaeftsstelle/vorschlaege" current={isDecisionPage(pathname)}>
      Vorschläge{count > 0 ? ` (${count.toLocaleString('de-DE')})` : ''}
    </MenuLink>
  );
}
