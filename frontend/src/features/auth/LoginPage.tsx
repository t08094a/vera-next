/**
 * Login with user name and password (FR-001, FR-002, FR-008, contracts/ui.md).
 *
 * A real form, so password managers can fill it; pasting is allowed. The password is sent
 * exactly as entered. Every failure shows the same neutral message.
 */
import { Link, useSearchParams } from 'react-router';
import { useState, type SyntheticEvent } from 'react';
import { apiRequest } from '../../shared/api/client';
import { useSession } from '../../app/SessionContext';
import { OrganisationIntro } from '../../shared/ui/OrganisationText';
import { PendingCheckNotice } from '../check/PendingCheckNotice';
import { LOGIN_FAILED, loginRefusal } from './messages';

/**
 * The login page.
 *
 * @returns the page
 */
export function LoginPage(): React.JSX.Element {
  const { refresh, refusal, setRefusal } = useSession();
  const refusalText = refusal === undefined ? undefined : loginRefusal(refusal);
  const [params] = useSearchParams();
  const expired = params.get('grund') === 'abgelaufen';
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [failed, setFailed] = useState(false);
  const [sending, setSending] = useState(false);

  /**
   * Sends the first factor.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setRefusal(undefined);
    setSending(true);
    try {
      await apiRequest('POST', '/api/auth/login', { username, password });
      await refresh();
    } catch {
      setFailed(true);
      setPassword('');
    } finally {
      setSending(false);
    }
  }

  return (
    <form method="post" className="access-page" onSubmit={(event) => void submit(event)}>
      <h1>Anmelden</h1>
      <OrganisationIntro />
      <PendingCheckNotice />
      {expired && (
        <p role="status" className="notice">
          Ihre Sitzung ist abgelaufen. Eingaben in Mandatsformularen sind als Entwurf gesichert und
          nach der Anmeldung wieder verfügbar.
        </p>
      )}
      {refusalText !== undefined && (
        <p role="alert">
          {refusalText}
          {refusal === 'RESET_PENDING' && (
            <>
              {' '}
              <Link to="/zugang-zuruecksetzen">Zugang mit Rücksetzcode neu einrichten</Link>
            </>
          )}
        </p>
      )}
      {failed && <p role="alert">{LOGIN_FAILED}</p>}
      <label>
        Benutzerkennung
        <input
          name="username"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          required
          maxLength={64}
          value={username}
          onChange={(event) => {
            setUsername(event.target.value);
          }}
        />
      </label>
      <label>
        Passwort
        <input
          name="password"
          type="password"
          autoComplete="current-password"
          required
          maxLength={128}
          value={password}
          onChange={(event) => {
            setPassword(event.target.value);
          }}
        />
      </label>
      <button type="submit" className="primary" disabled={sending}>
        Weiter
      </button>
      <p className="hint">
        Für die Anmeldung setzt diese Anwendung technisch notwendige Cookies, darunter ein Cookie,
        an dem sie dieses Gerät wiedererkennt.
      </p>
      <p>
        Noch kein Konto? <Link to="/konto-anlegen">Konto mit Einladungscode anlegen</Link>
      </p>
      <p>
        <Link to="/zugang-zuruecksetzen">Zugang verloren? Mit Rücksetzcode neu einrichten</Link>
      </p>
    </form>
  );
}
