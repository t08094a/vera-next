/**
 * Mandate list (skeleton of US1): the target after login with the hint on the previous login
 * (FR-053) and the way to a new mandate. The list itself follows with US3.
 */
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';

/**
 * Formats a time for the hint in German.
 *
 * @param iso the time from the server
 * @returns date and time in Europe/Berlin
 */
function formatTime(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * The mandate page.
 *
 * @returns the page
 */
export function MandateListPage(): React.JSX.Element {
  const { state } = useSession();
  const previous = state?.previousLogin;
  return (
    <section>
      <h1>Meine Mandate</h1>
      <p>
        <Link to="/mandate/neu">Neues Mandat</Link>
      </p>
      {previous !== undefined && previous !== null && (
        <p className="previous-login">
          {previous.at === undefined || previous.at === null
            ? 'Dies ist Ihre erste Anmeldung.'
            : `Letzte Anmeldung: ${formatTime(previous.at)}.`}{' '}
          Fehlgeschlagene Anmeldeversuche seitdem: {previous.failedAttemptsSince}.
        </p>
      )}
    </section>
  );
}
