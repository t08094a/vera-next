/**
 * Navigation between the pages of the administration (002 contracts/ui.md: Routen; 004
 * contracts/ui.md: Routen).
 */
import { useEffect, useState } from 'react';
import { NavLink } from 'react-router';
import { getRetentionOverview, needsAttention } from './retentionApi';

/**
 * Links to the pages of the administration. „Aufbewahrung“ carries a mark with text for screen
 * readers when an approval, a confirmation after a restore or a requested lifting waits.
 *
 * @returns the navigation
 */
export function AdminNav(): React.JSX.Element {
  const [attention, setAttention] = useState(false);

  useEffect(() => {
    let active = true;
    getRetentionOverview().then(
      (overview) => {
        if (active) {
          setAttention(needsAttention(overview));
        }
      },
      () => {
        // The mark is a hint only; without an answer the navigation works as before.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  return (
    <nav aria-label="Verwaltung" className="admin-nav">
      <NavLink to="/verwaltung/freigaben">Freigaben</NavLink>{' '}
      <NavLink to="/verwaltung/einladungen">Einladungscodes</NavLink>{' '}
      <NavLink to="/verwaltung/konten">Konten und Rollen</NavLink>{' '}
      <NavLink to="/verwaltung/aufbewahrung">
        Aufbewahrung
        {attention && (
          <>
            {' '}
            <span aria-hidden="true">●</span>
            <span className="visually-hidden">(Aktion erforderlich)</span>
          </>
        )}
      </NavLink>
    </nav>
  );
}
