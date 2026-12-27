/**
 * Menu item „Meine Entwürfe“ with the number of own drafts (025 FR-005, contracts/ui.md); the
 * number is read again on every change of the page.
 */
import { useEffect, useState } from 'react';
import { useLocation } from 'react-router';
import { MenuLink } from '../../app/MenuLink';
import { countDrafts } from './draftsApi';

/**
 * The menu item.
 *
 * @returns the link
 */
export function DraftsMenuLink(): React.JSX.Element {
  const { pathname } = useLocation();
  const [count, setCount] = useState(0);

  useEffect(() => {
    let active = true;
    countDrafts().then(
      (numbers) => {
        if (active) {
          setCount(numbers.count);
        }
      },
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, [pathname]);

  return (
    <MenuLink to="/entwuerfe">Meine Entwürfe{count > 0 ? ` (${String(count)})` : ''}</MenuLink>
  );
}
