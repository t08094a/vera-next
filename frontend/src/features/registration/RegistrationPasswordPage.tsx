/**
 * Page `/konto-anlegen/passwort`: the user name assigned by the system and the own password (002
 * US2; FR-011, FR-012; contracts/ui.md: Kontoanlage).
 *
 * The user name is shown and also given to password managers in a hidden field, so both are stored
 * together. Aborting removes the provisional data; the code stays valid.
 */
import { useState, type SyntheticEvent } from 'react';
import { useNavigate } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { passwordRejection } from '../auth/messages';
import { abortRegistration, setRegistrationPassword } from './registrationApi';

/** Minimum and maximum length (001 FR-006). */
const MIN_LENGTH = 15;
const MAX_LENGTH = 128;

/**
 * The page of the own password.
 *
 * @returns the page
 */
export function RegistrationPasswordPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const navigate = useNavigate();
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const username = state?.username ?? '';
  const deadline = state?.registrationExpiresAt;

  /**
   * Sends the own password.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await setRegistrationPassword(password);
      await refresh();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'REGISTRATION_EXPIRED') {
        await refresh();
        void navigate('/konto-anlegen', { state: { expired: true } });
        return;
      }
      setMessage(passwordRejection(error instanceof ApiProblem ? error.code : ''));
    } finally {
      setSending(false);
    }
  }

  /** Aborts the account creation. */
  async function abort(): Promise<void> {
    try {
      await abortRegistration();
    } finally {
      await refresh();
      void navigate('/konto-anlegen');
    }
  }

  return (
    <section>
      <h1>Eigenes Passwort festlegen</h1>
      <p>
        Ihre Benutzerkennung lautet <output className="username-display">{username}</output>. Bitte
        notieren Sie sie oder lassen Sie Ihren Passwortmanager beides speichern.
      </p>
      {deadline !== undefined && deadline !== null && (
        <p>
          Die Kontoanlage muss bis {formatDateTime(deadline)} abgeschlossen sein; nach 15 Minuten
          ohne Eingabe endet sie vorher.
        </p>
      )}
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
      <p>
        Sie können die Kontoanlage abbrechen. Ihr Code bleibt gültig, bis er abläuft.{' '}
        <button type="button" onClick={() => void abort()}>
          Kontoanlage abbrechen
        </button>
      </p>
    </section>
  );
}
