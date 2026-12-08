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
 * @param props the properties
 * @param props.attention the state from the page „Aufbewahrung“, which knows it after each of its
 *     actions; without it the navigation loads the overview itself
 * @returns the navigation
 */
export function AdminNav({
  attention: known,
}: {
  readonly attention?: boolean | undefined;
}): React.JSX.Element {
  const [loaded, setLoaded] = useState(false);
  const attention = known ?? loaded;

  useEffect(() => {
    if (known !== undefined) {
      return undefined;
    }
    let active = true;
    getRetentionOverview().then(
      (overview) => {
        if (active) {
          setLoaded(needsAttention(overview));
        }
      },
      () => {
        // The mark is a hint only; without an answer the navigation works as before.
      },
    );
    return () => {
      active = false;
    };
  }, [known]);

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
