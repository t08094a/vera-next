/**
 * Second step of the initial setup: register a passkey, receive and confirm the recovery codes
 * (FR-005, FR-007, contracts/ui.md).
 *
 * The codes are shown exactly once, grouped for reading and copyable without grouping. "Weiter"
 * is possible only after confirming that they are kept safe.
 */
import { useState } from 'react';
import { ApiProblem, apiRequest, navigation } from '../../shared/api/client';
import { useSession, type AuthState } from '../../app/SessionContext';
import { ResetDeadline } from '../reset/ResetDeadline';
import { NO_PASSKEY_SUPPORT, PASSKEY_FAILED } from './messages';
import { PasskeyError, registerPasskey, supportsPasskeys } from './webauthn';

/** Hint if the passkey is registered but the codes could not be fetched. */
const CODES_FAILED =
  'Der Passkey ist registriert, die Ersatzcodes konnten aber nicht abgerufen werden. Bitte erneut versuchen.';

/** Hint if the confirmation of the codes failed. */
const COMPLETION_FAILED =
  'Die Einrichtung wurde nicht abgeschlossen. Bitte erneut auf „Weiter“ klicken.';

/** Characters per display group of a recovery code. */
const GROUP_SIZE = 4;

/**
 * Groups a recovery code for reading.
 *
 * @param code the code
 * @returns the code in groups of four
 */
export function groupRecoveryCode(code: string): string {
  return code.match(new RegExp(`.{1,${String(GROUP_SIZE)}}`, 'g'))?.join(' ') ?? code;
}

/**
 * The page for passkey and recovery codes.
 *
 * @returns the page
 */
export function PasskeyEnrollmentPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [label, setLabel] = useState('Mein Gerät');
  const [codes, setCodes] = useState<readonly string[] | undefined>(undefined);
  const [confirmed, setConfirmed] = useState(false);
  const [message, setMessage] = useState<string | undefined>(
    supportsPasskeys() ? undefined : NO_PASSKEY_SUPPORT,
  );
  const [sending, setSending] = useState(false);
  const [registered, setRegistered] = useState(false);
  const resetting = state?.step === 'RESET_PASSKEY';

  /**
   * Registers the passkey, once, and fetches the recovery codes. If only the fetch fails, a new
   * attempt fetches the codes again without registering a second passkey.
   */
  async function register(): Promise<void> {
    setSending(true);
    try {
      if (!registered) {
        await registerPasskey(label);
        setRegistered(true);
      }
    } catch (error: unknown) {
      setMessage(
        error instanceof PasskeyError && error.reason === 'UNSUPPORTED'
          ? NO_PASSKEY_SUPPORT
          : PASSKEY_FAILED,
      );
      setSending(false);
      return;
    }
    try {
      const issued = await apiRequest<{ recoveryCodes: string[] }>(
        'POST',
        '/api/auth/recovery-codes',
      );
      setCodes(issued.recoveryCodes);
      setMessage(undefined);
    } catch {
      setMessage(CODES_FAILED);
    } finally {
      setSending(false);
    }
  }

  /** Confirms the codes and completes the setup. */
  async function complete(): Promise<void> {
    setSending(true);
    try {
      const next = await apiRequest<AuthState>('POST', '/api/auth/recovery-codes/acknowledge');
      setMessage(undefined);
      if (
        state?.step === 'REGISTRATION_PASSKEY' &&
        next.step === 'AUTHENTICATED' &&
        next.roles?.includes('ADMINISTRATOR') === true
      ) {
        // First setup with a setup code (002 US5): start with the invitation codes.
        navigation.toFirstSetupDone();
        return;
      }
      await refresh();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'REGISTRATION_EXPIRED') {
        // The account creation ended meanwhile (002 FR-009, FR-012); start again with the code.
        navigation.toRegistration(true);
        return;
      }
      if (error instanceof ApiProblem && error.code === 'RESET_EXPIRED') {
        // The reset ended meanwhile (003 FR-013); start again with the code.
        navigation.toReset(true);
        return;
      }
      setMessage(COMPLETION_FAILED);
    } finally {
      setSending(false);
    }
  }

  /** Copies the codes without grouping. */
  function copy(): void {
    if (codes !== undefined) {
      void navigator.clipboard.writeText(codes.join('\n'));
    }
  }

  if (codes === undefined) {
    return (
      <section className="access-page">
        <h1>Passkey registrieren</h1>
        <p>
          Ein Passkey ist Ihr zweiter Faktor. Sie bestätigen ihn mit PIN, Fingerabdruck oder
          Gesichtserkennung. Ein zweiter Passkey auf einem anderen Gerät wird empfohlen.
        </p>
        {resetting && (
          <>
            <p>
              Ihre alten Passkeys und Ersatzcodes werden mit dem Abschluss entfernt; bis dahin
              gelten weder alte noch neue Faktoren.
            </p>
            <ResetDeadline deadline={state.resetExpiresAt} />
          </>
        )}
        {message !== undefined && <p role="alert">{message}</p>}
        <label>
          Name des Passkeys
          <input
            name="label"
            autoComplete="off"
            maxLength={100}
            value={label}
            onChange={(event) => {
              setLabel(event.target.value);
            }}
          />
        </label>
        <button
          type="button"
          className="primary"
          disabled={sending}
          onClick={() => void register()}
        >
          {registered ? 'Ersatzcodes abrufen' : 'Passkey registrieren'}
        </button>
      </section>
    );
  }

  return (
    <section className="access-page">
      <h1>Ersatzcodes sichern</h1>
      <p>
        Mit jedem dieser Codes können Sie sich einmal anmelden, wenn kein Passkey verfügbar ist. Sie
        werden nur jetzt angezeigt. Bewahren Sie sie getrennt von Passwort und Passkey auf.
      </p>
      <ol className="recovery-codes">
        {codes.map((code) => (
          <li key={code}>
            <code>{groupRecoveryCode(code)}</code>
          </li>
        ))}
      </ol>
      <button type="button" onClick={copy}>
        Codes kopieren
      </button>
      <label>
        <input
          type="checkbox"
          checked={confirmed}
          onChange={(event) => {
            setConfirmed(event.target.checked);
          }}
        />
        Ich habe die Ersatzcodes sicher aufbewahrt.
      </label>
      {message !== undefined && <p role="alert">{message}</p>}
      <button
        type="button"
        className="primary"
        disabled={!confirmed || sending}
        onClick={() => void complete()}
      >
        Weiter
      </button>
    </section>
  );
}
