/**
 * Page `/zugang-zuruecksetzen/passwort`: the new password of a reset (003 US2; FR-013;
 * contracts/ui.md: Zugang zurücksetzen).
 *
 * The user name is shown and also given to password managers in a hidden field. The password
 * applies only after the completion; until then the account has no working factors.
 */
import { useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, navigation } from '../../shared/api/client';
import { passwordRejection } from '../auth/messages';
import { ResetDeadline } from './ResetDeadline';
import { setResetPassword } from './resetApi';

/** Minimum and maximum length (001 FR-006). */
const MIN_LENGTH = 15;
const MAX_LENGTH = 128;

/**
 * The page of the new password.
 *
 * @returns the page
 */
export function ResetPasswordPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const username = state?.username ?? '';

  /**
   * Sends the new password.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await setResetPassword(password);
      await refresh();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'RESET_EXPIRED') {
        navigation.toReset(true);
        return;
      }
      setMessage(passwordRejection(error instanceof ApiProblem ? error.code : ''));
    } finally {
      setSending(false);
    }
  }

  return (
    <section>
      <h1>Neues Passwort festlegen</h1>
      <p>
        Ihre Benutzerkennung lautet <output className="username-display">{username}</output>. Bitte
        aktualisieren Sie Ihren Passwortmanager mit dem neuen Passwort. Ihre alten Passkeys werden
        mit dem Abschluss entfernt.
      </p>
      <ResetDeadline deadline={state?.resetExpiresAt} />
      <form method="post" onSubmit={(event) => void submit(event)}>
        {message !== undefined && <p role="alert">{message}</p>}
        <input
          type="text"
          name="username"
          autoComplete="username"
          value={username}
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
    </section>
  );
}
