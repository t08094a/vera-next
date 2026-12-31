/**
 * Menu item „Meldungen“ with the number of new notices (046 FR-015, contracts/ui.md); the number is
 * read again on every change of the page and after a notice may have changed its state.
 */
import { useLocation } from 'react-router';
import { MenuLink } from '../../app/MenuLink';
import { useMenuCount } from '../../app/useMenuCount';
import { isDecisionPage } from './ProposalsMenuLink';
import { countNewNotices, NOTICES_CHANGED_EVENT } from './officeApi';

/**
 * The menu item.
 *
 * @returns the link
 */
export function OfficeMenuLink(): React.JSX.Element {
  const { pathname } = useLocation();
  const count = useMenuCount(countNewNotices, NOTICES_CHANGED_EVENT);
  return (
    <MenuLink
      to="/geschaeftsstelle"
      current={
        pathname.startsWith('/geschaeftsstelle') &&
        !isDecisionPage(pathname) &&
        !pathname.startsWith('/geschaeftsstelle/fragen') &&
        pathname !== '/geschaeftsstelle/uebergaben'
      }
    >
      Meldungen{count}
    </MenuLink>
  );
}
