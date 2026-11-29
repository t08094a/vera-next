/**
 * Mandate list (skeleton of US1): the target after login with the hint on the previous login
 * (FR-053). The list itself follows with US3.
 */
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
