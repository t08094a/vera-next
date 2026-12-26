/**
 * First step of the initial setup: replace the start password (FR-005, FR-006, FR-008,
 * contracts/ui.md).
 *
 * The field with its length, its message and the user name for password managers is
 * {@link NewPasswordField}.
 */
import { useState, type SyntheticEvent } from 'react';
import { ApiProblem, apiRequest } from '../../shared/api/client';
import { useSession } from '../../app/SessionContext';
import { passwordRejection } from './messages';
import { NewPasswordField } from './NewPasswordField';

/**
 * The page for the own password.
 *
 * @returns the page
 */
export function InitialPasswordPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Sends the own password.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await apiRequest('POST', '/api/auth/initial-password', { newPassword: password });
      await refresh();
    } catch (error: unknown) {
      setMessage(passwordRejection(error instanceof ApiProblem ? error.code : ''));
    } finally {
      setSending(false);
    }
  }

  return (
    <form method="post" className="access-page" onSubmit={(event) => void submit(event)}>
      <h1>Eigenes Passwort festlegen</h1>
      <p>
        Bitte ersetzen Sie das Startpasswort durch ein eigenes Passwort mit mindestens 15 Zeichen.
        Leerzeichen und Umlaute sind erlaubt; ein Passwortmanager hilft beim Erzeugen.
      </p>
      <NewPasswordField
        username={state?.username ?? ''}
        password={password}
        onChange={setPassword}
        rejection={message}
      />
      <button type="submit" className="primary" disabled={sending}>
        Passwort speichern
      </button>
    </form>
  );
}
