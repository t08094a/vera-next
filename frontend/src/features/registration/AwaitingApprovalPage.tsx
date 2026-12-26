/**
 * Page `/freigabe-ausstehend`: hint for an account waiting for approval (002 US4; FR-014;
 * contracts/ui.md: Routen).
 *
 * The page asks for the state again when the tab becomes visible; after the approval the router
 * moves on to the mandates without a new login (US4-3). Access is decided by the server only.
 */
import { useEffect } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';

/**
 * The page of the waiting account.
 *
 * @returns the page
 */
export function AwaitingApprovalPage(): React.JSX.Element {
  const { state, refresh } = useSession();

  useEffect(() => {
    /** Loads the state again when the tab is shown. */
    function onVisible(): void {
      if (document.visibilityState !== 'hidden') {
        void refresh();
      }
    }
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [refresh]);

  return (
    <section className="access-page">
      <h1>Freigabe ausstehend</h1>
      <p>
        Ihr Konto wartet auf die Freigabe durch den Administrator. Bis dahin können Sie keine
        Mandate sehen oder bearbeiten.
      </p>
      <p>
        Ihre Benutzerkennung: <strong>{state?.username ?? ''}</strong>. Der Administrator fragt Sie
        vor der Freigabe danach.
      </p>
      <p>
        Passwort, Passkeys, Ersatzcodes und Sitzungen können Sie schon jetzt unter{' '}
        <Link to="/konto">Zugang verwalten</Link> ändern.
      </p>
    </section>
  );
}
