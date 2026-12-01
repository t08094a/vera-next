/**
 * Page `/konto-anlegen`: privacy notice and entry of the invitation or setup code (002 US2, US5;
 * FR-008 to FR-010, FR-025; contracts/ui.md: Kontoanlage).
 *
 * Every refusal gets the same message, whatever the reason (FR-009). The code is sent as entered;
 * the server ignores case, spaces and hyphens.
 */
import { useId, useState, type SyntheticEvent } from 'react';
import { useLocation } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem } from '../../shared/api/client';
import { PrivacyNotice } from './PrivacyNotice';
import { redeemInvitation } from './registrationApi';

/** Longest entry (data-model.md: Validierungsregeln code). */
const MAX_CODE = 32;

/** Neutral message for every refused code (FR-009). */
export const CODE_REJECTED =
  'Der Code ist nicht gültig. Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.';

/**
 * Describes a refused entry.
 *
 * @param error the error
 * @returns the German message
 */
function refusal(error: unknown): string {
  if (error instanceof ApiProblem && error.code === 'TOO_MANY_ATTEMPTS') {
    const seconds = error.retryAfterSeconds;
    const wait =
      seconds === undefined
        ? 'einen Moment'
        : seconds < 120
          ? `${String(seconds)} Sekunden`
          : `${String(Math.ceil(seconds / 60))} Minuten`;
    return `Zu viele Versuche. Bitte warten Sie ${wait} und versuchen Sie es dann erneut.`;
  }
  return CODE_REJECTED;
}

/**
 * The page of the code entry.
 *
 * @returns the page
 */
export function RegistrationCodePage(): React.JSX.Element {
  const { refresh } = useSession();
  const location = useLocation();
  const codeId = useId();
  const [code, setCode] = useState('');
  const [message, setMessage] = useState<string | undefined>(
    (location.state as { expired?: boolean } | null)?.expired === true
      ? 'Die Kontoanlage wurde beendet. Ihr Code gilt weiter, sofern er nicht abgelaufen ist; bitte beginnen Sie erneut.'
      : undefined,
  );
  const [sending, setSending] = useState(false);

  /**
   * Sends the code.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await redeemInvitation(code);
      setMessage(undefined);
      await refresh();
    } catch (error: unknown) {
      setMessage(refusal(error));
    } finally {
      setSending(false);
    }
  }

  return (
    <section>
      <h1>Konto mit Einladungscode anlegen</h1>
      <PrivacyNotice />
      <form method="post" autoComplete="off" onSubmit={(event) => void submit(event)}>
        {message !== undefined && <p role="alert">{message}</p>}
        <label htmlFor={codeId}>Einladungscode</label>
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
        <button type="submit" disabled={sending}>
          Code prüfen
        </button>
      </form>
    </section>
  );
}
