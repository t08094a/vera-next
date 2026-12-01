/**
 * First step of the initial setup: replace the start password (FR-005, FR-006, FR-008,
 * contracts/ui.md).
 *
 * The hidden user name field lets password managers store the new password for the right
 * account. Length is checked by the browser and again by the server; the password is sent
 * exactly as entered.
 */
import { useState, type SyntheticEvent } from 'react';
import { ApiProblem, apiRequest } from '../../shared/api/client';
import { useSession } from '../../app/SessionContext';
import { passwordRejection } from './messages';

/** Minimum and maximum length (FR-006). */
const MIN_LENGTH = 15;
const MAX_LENGTH = 128;

/**
 * The page for the own password.
 *
 * @returns the page
 */
export function InitialPasswordPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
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
    <form method="post" onSubmit={(event) => void submit(event)}>
      <h1>Eigenes Passwort festlegen</h1>
      <p>
        Bitte ersetzen Sie das Startpasswort durch ein eigenes Passwort mit mindestens 15 Zeichen.
        Leerzeichen und Umlaute sind erlaubt; ein Passwortmanager hilft beim Erzeugen.
      </p>
      {message !== undefined && <p role="alert">{message}</p>}
      <input
        type="text"
        name="username"
        autoComplete="username"
        value={state?.username ?? ''}
        readOnly
        hidden
      />
      <label>
        Neues Passwort
        <input
          name="new-password"
          type={visible ? 'text' : 'password'}
          autoComplete="new-password"
          required
          minLength={MIN_LENGTH}
          maxLength={MAX_LENGTH}
          value={password}
          onChange={(event) => {
            setPassword(event.target.value);
          }}
        />
      </label>
      <label>
        <input
          type="checkbox"
          checked={visible}
          onChange={(event) => {
            setVisible(event.target.checked);
          }}
        />
        Passwort anzeigen
      </label>
      <button type="submit" disabled={sending}>
        Passwort speichern
      </button>
    </form>
  );
}
