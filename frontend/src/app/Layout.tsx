/**
 * Frame of every page: title and, after login, "Abmelden" (contracts/ui.md: Routen).
 */
import { Outlet } from 'react-router';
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
