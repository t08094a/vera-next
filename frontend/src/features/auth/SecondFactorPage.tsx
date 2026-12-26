/**
 * Second factor: passkey, or a recovery code instead (FR-001, FR-003, contracts/ui.md).
 */
import { useState, type SyntheticEvent } from 'react';
import { ApiProblem, apiRequest } from '../../shared/api/client';
import { useSession } from '../../app/SessionContext';
import { LOGIN_FAILED, loginRefusal, NO_PASSKEY_SUPPORT, PASSKEY_FAILED } from './messages';
import { loginWithPasskey, PasskeyError, supportsPasskeys } from './webauthn';

/**
 * Removes grouping characters and writes the code in upper case, as the server expects it.
 *
 * @param input the typed code
 * @returns the code without spaces and hyphens
 */
export function normalizeRecoveryCode(input: string): string {
  return input.replace(/[\s-]+/gu, '').toUpperCase();
}

/**
 * The page of the second factor.
 *
 * @returns the page
 */
export function SecondFactorPage(): React.JSX.Element {
  const { refresh, setRefusal } = useSession();

  /**
   * Handles a refusal after both factors: the session has ended, the login page shows the reason
   * (003 research R8).
   *
   * @param code the problem code of the server, if any
   * @returns true if it was such a refusal
   */
  async function refused(code: string | undefined): Promise<boolean> {
    if (code === undefined || loginRefusal(code) === undefined) {
      return false;
    }
    setRefusal(code);
    await refresh();
    return true;
  }
  const [message, setMessage] = useState<string | undefined>(
    supportsPasskeys() ? undefined : NO_PASSKEY_SUPPORT,
  );
  const [code, setCode] = useState('');
  const [sending, setSending] = useState(false);

  /** Runs the passkey ceremony after the click. */
  async function confirmWithPasskey(): Promise<void> {
    setSending(true);
    try {
      await loginWithPasskey();
      await refresh();
    } catch (error: unknown) {
      if (error instanceof PasskeyError && (await refused(error.code))) {
        return;
      }
      setMessage(
        error instanceof PasskeyError && error.reason === 'UNSUPPORTED'
          ? NO_PASSKEY_SUPPORT
          : PASSKEY_FAILED,
      );
    } finally {
      setSending(false);
    }
  }

  /**
   * Sends a recovery code.
   *
   * @param event the submit event
   */
  async function submitRecoveryCode(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setSending(true);
    try {
      await apiRequest('POST', '/api/auth/recovery-code', {
        recoveryCode: normalizeRecoveryCode(code),
      });
      await refresh();
    } catch (error: unknown) {
      setCode('');
      if (error instanceof ApiProblem && (await refused(error.code))) {
        return;
      }
      setMessage(LOGIN_FAILED);
    } finally {
      setSending(false);
    }
  }

  return (
    <section className="access-page">
      <h1>Zweiter Faktor</h1>
      {message !== undefined && <p role="alert">{message}</p>}
      <button
        type="button"
        className="primary"
        disabled={sending}
        onClick={() => void confirmWithPasskey()}
      >
        Mit Passkey bestätigen
      </button>
      <form method="post" onSubmit={(event) => void submitRecoveryCode(event)}>
        <h2>Kein Passkey zur Hand?</h2>
        <label>
          Ersatzcode
          <input
            name="recoveryCode"
            autoComplete="one-time-code"
            autoCapitalize="characters"
            spellCheck={false}
            required
            maxLength={40}
            value={code}
            onChange={(event) => {
              setCode(event.target.value);
            }}
          />
        </label>
        <button type="submit" disabled={sending}>
          Mit Ersatzcode anmelden
        </button>
      </form>
    </section>
  );
}
