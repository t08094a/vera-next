/**
 * Navigation between the pages of the administration (002 contracts/ui.md: Routen).
 */
import { NavLink } from 'react-router';

/**
 * Links to the three pages of the administration.
 *
 * @returns the navigation
 */
export function AdminNav(): React.JSX.Element {
  return (
    <nav aria-label="Verwaltung" className="admin-nav">
      <NavLink to="/verwaltung/freigaben">Freigaben</NavLink>{' '}
      <NavLink to="/verwaltung/einladungen">Einladungscodes</NavLink>{' '}
      <NavLink to="/verwaltung/konten">Konten und Rollen</NavLink>
    </nav>
  );
}
