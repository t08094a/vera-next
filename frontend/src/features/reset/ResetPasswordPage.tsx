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
import { NewPasswordField } from '../auth/NewPasswordField';
import { ResetDeadline } from './ResetDeadline';
import { setResetPassword } from './resetApi';

/**
 * The page of the new password.
 *
 * @returns the page
 */
export function ResetPasswordPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [password, setPassword] = useState('');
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
    <section className="access-page">
      <h1>Neues Passwort festlegen</h1>
      <p>
        Ihre Benutzerkennung lautet <output className="username-display">{username}</output>. Bitte
        aktualisieren Sie Ihren Passwortmanager mit dem neuen Passwort. Ihre alten Passkeys werden
        mit dem Abschluss entfernt.
      </p>
      <ResetDeadline deadline={state?.resetExpiresAt} />
      <form method="post" onSubmit={(event) => void submit(event)}>
        <NewPasswordField
          username={username}
          password={password}
          onChange={setPassword}
          rejection={message}
        />
        <button type="submit" className="primary" disabled={sending}>
          Passwort speichern
        </button>
      </form>
    </section>
  );
}
