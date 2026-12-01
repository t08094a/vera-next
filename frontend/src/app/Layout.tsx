/**
 * Frame of every page: title, navigation by roles and, after login, "Abmelden" (contracts/ui.md:
 * Routen; 002 contracts/ui.md: Routen).
 */
import { Link, Outlet } from 'react-router';
import { hasRole } from './Router';
import { useSession } from './SessionContext';

/**
 * Page frame with the current page inside.
 *
 * @returns the layout
 */
export function Layout(): React.JSX.Element {
  const { state, logout } = useSession();
  const loggedIn = state !== undefined && state.step !== 'ANONYMOUS';

  /** Ends the session; errors are handled inside {@link logout}. */
  function handleLogout(): void {
    void logout();
  }

  return (
    <>
      <header className="app-header">
        <span className="app-title">VERA next</span>
        {state !== undefined &&
          (state.step === 'AUTHENTICATED' || state.step === 'AWAITING_APPROVAL') && (
            <nav aria-label="Hauptmenü">
              {state.step === 'AUTHENTICATED' && hasRole(state, 'TRUSTED_PERSON') && (
                <>
                  <Link to="/mandate">Meine Mandate</Link>{' '}
                </>
              )}
              {state.step === 'AUTHENTICATED' && hasRole(state, 'ADMINISTRATOR') && (
                <>
                  <Link to="/verwaltung/freigaben">Verwaltung</Link>{' '}
                </>
              )}
              <Link to="/konto">Zugang verwalten</Link>
            </nav>
          )}
        {loggedIn && (
          <button type="button" onClick={handleLogout}>
            Abmelden
          </button>
        )}
      </header>
      <main>
        <Outlet />
      </main>
    </>
  );
}
