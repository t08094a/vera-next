/**
 * Menu item „Meldungen“ with the number of new notices (046 FR-015, contracts/ui.md); the number is
 * read again on every change of the page and after a notice may have changed its state.
 */
import { useEffect, useState } from 'react';
import { useLocation } from 'react-router';
import { MenuLink } from '../../app/MenuLink';
import { isDecisionPage } from './ProposalsMenuLink';
import { countNewNotices, NOTICES_CHANGED_EVENT } from './officeApi';

/**
 * The menu item.
 *
 * @returns the link
 */
export function OfficeMenuLink(): React.JSX.Element {
  const { pathname } = useLocation();
  const [count, setCount] = useState(0);

  useEffect(() => {
    let latest = 0;

    /** Reads the number; only the newest request counts. */
    function read(): void {
      latest += 1;
      const own = latest;
      countNewNotices().then(
        (newItems) => {
          if (own === latest) {
            setCount(newItems);
          }
        },
        () => undefined,
      );
    }
    read();
    window.addEventListener(NOTICES_CHANGED_EVENT, read);
    return () => {
      latest = -1;
      window.removeEventListener(NOTICES_CHANGED_EVENT, read);
    };
  }, [pathname]);

  return (
    <MenuLink
      to="/geschaeftsstelle"
      current={
        pathname.startsWith('/geschaeftsstelle') &&
        !isDecisionPage(pathname) &&
        pathname !== '/geschaeftsstelle/uebergaben'
      }
    >
      Meldungen{count > 0 ? ` (${count.toLocaleString('de-DE')})` : ''}
    </MenuLink>
  );
}
