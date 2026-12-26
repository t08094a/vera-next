/**
 * Page `/zugang-zuruecksetzen`: privacy notice and entry of user name and reset code (003 US2;
 * FR-012, FR-021; contracts/ui.md: Zugang zurücksetzen).
 *
 * Every refusal gets the same message, whatever the reason (FR-012). The code is sent as entered;
 * the server ignores case, spaces and hyphens.
 */
import { useId, useState, type SyntheticEvent } from 'react';
import { useSearchParams } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { OrganisationIntro } from '../../shared/ui/OrganisationText';
import { PrivacyNotice } from '../registration/PrivacyNotice';
import { tooManyAttempts } from '../registration/RegistrationCodePage';
import { redeemResetCode } from './resetApi';
import { approvedResetNotice } from './resetNotice';

/** Longest user name (data-model.md: Validierungsregeln username). */
const MAX_USERNAME = 64;

/** Longest entry of the code (data-model.md: Validierungsregeln code). */
const MAX_CODE = 32;

/** Neutral message for every refused combination (FR-012). */
export const RESET_REJECTED =
  'Benutzerkennung oder Rücksetzcode sind nicht gültig. Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.';

/** Message after a reset that ended before its completion. */
export const RESET_ENDED =
  'Das Zurücksetzen wurde beendet. Ihr Rücksetzcode gilt weiter, sofern er nicht abgelaufen, widerrufen oder ersetzt ist; bitte beginnen Sie erneut.';

/**
 * The page of the code entry of the reset.
 *
 * @returns the page
 */
export function ResetCodePage(): React.JSX.Element {
  const { refresh } = useSession();
  const [search] = useSearchParams();
  const usernameId = useId();
  const codeId = useId();
  const [username, setUsername] = useState('');
  const [code, setCode] = useState('');
  const [message, setMessage] = useState<string | undefined>(
    search.get('beendet') === '1' ? RESET_ENDED : undefined,
  );
  const [sending, setSending] = useState(false);
  const supplement = approvedResetNotice();

  /**
   * Sends user name and code.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await redeemResetCode(username, code);
      setMessage(undefined);
      await refresh();
    } catch (error: unknown) {
      setMessage(tooManyAttempts(error) ?? RESET_REJECTED);
    } finally {
      setSending(false);
    }
  }

  return (
    <section className="access-page">
      <h1>Zugang zurücksetzen</h1>
      <OrganisationIntro />
      <p>
        Mit dem Rücksetzcode Ihres Administrators richten Sie Passwort, Passkey und Ersatzcodes neu
        ein. Ihre Mandate bleiben erhalten.
      </p>
      <PrivacyNotice />
      {supplement !== undefined && <PrivacyNotice text={supplement} />}
      <form method="post" autoComplete="off" onSubmit={(event) => void submit(event)}>
        {message !== undefined && <p role="alert">{message}</p>}
        <label htmlFor={usernameId}>Benutzerkennung</label>
        <input
          id={usernameId}
          name="username"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          required
          maxLength={MAX_USERNAME}
          value={username}
          onChange={(event) => {
            setUsername(event.target.value);
          }}
        />
        <label htmlFor={codeId}>Rücksetzcode</label>
        <input
          id={codeId}
          name="code"
          autoComplete="one-time-code"
          autoCapitalize="characters"
          spellCheck={false}
          required
          maxLength={MAX_CODE}
          value={code}
          onChange={(event) => {
            setCode(event.target.value);
          }}
        />
        <button type="submit" className="primary" disabled={sending}>
          Code prüfen
        </button>
      </form>
    </section>
  );
}
