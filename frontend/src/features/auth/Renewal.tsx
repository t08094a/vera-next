/**
 * The renewed login with password and passkey or recovery code (FR-051; 002 FR-001, FR-016,
 * FR-023). Used on `/konto` and on the pages of the administration.
 */
import { useId, useState, type SyntheticEvent } from 'react';
import { formatDateTime } from '../../shared/format/date';
import { reauthenticate, reauthenticateWithRecoveryCode } from './accountApi';
import { LOGIN_FAILED } from './messages';
import { normalizeRecoveryCode } from './SecondFactorPage';
import { loginWithPasskey } from './webauthn';

/** Progress of the renewed login. */
export type RenewalProgress = 'none' | 'password' | 'complete';

/**
 * Returns the end of the renewed login while it is still in the future (code review 2026-12-04,
 * finding 1): an expired time counts as no renewed login, so the form is offered again.
 *
 * @param until end of the renewed login from the session state
 * @param now the current time in milliseconds
 * @returns the end, or undefined if there is none or it has passed
 */
export function validRenewal(
  until: string | null | undefined,
  now: number = Date.now(),
): string | undefined {
  return until !== undefined && until !== null && Date.parse(until) > now ? until : undefined;
}

/** Properties of {@link Renewal}. */
export interface RenewalProps {
  readonly renewal: RenewalProgress;
  /** What the renewed login is needed for; shown above the form. */
  readonly purpose?: string;
  readonly until: string | undefined;
  readonly onPassword: () => void;
  readonly onComplete: () => Promise<void>;
}

/**
 * The renewed login: password, then passkey or recovery code.
 *
 * @param props the properties
 * @returns the section
 */
export function Renewal(props: RenewalProps): React.JSX.Element {
  const passwordId = useId();
  const codeId = useId();
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [failure, setFailure] = useState<string | undefined>(undefined);

  /**
   * Sends the password.
   *
   * @param event the submit event
   */
  async function sendPassword(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    try {
      await reauthenticate(password);
      setFailure(undefined);
      props.onPassword();
    } catch {
      setFailure(LOGIN_FAILED);
    } finally {
      setPassword('');
    }
  }

  /**
   * Completes the renewed login with a second factor.
   *
   * @param factor the second factor
   */
  async function complete(factor: () => Promise<unknown>): Promise<void> {
    try {
      await factor();
      setFailure(undefined);
      await props.onComplete();
    } catch {
      setFailure(LOGIN_FAILED);
    }
  }

  if (props.until !== undefined && props.renewal !== 'password') {
    return (
      <p className="hint">
        Erneut angemeldet bis {formatDateTime(props.until)}. Änderungen sind bis dahin möglich.
      </p>
    );
  }
  return (
    <section aria-labelledby="renewal-title" className="box">
      <h2 id="renewal-title">Erneut anmelden</h2>
      <p>
        {props.purpose ??
          'Vor Änderungen an Passwort, Passkeys oder Ersatzcodes bitte erneut mit Passwort und Passkey anmelden.'}
      </p>
      {failure !== undefined && <p role="alert">{failure}</p>}
      {props.renewal !== 'password' ? (
        <form method="post" onSubmit={(event) => void sendPassword(event)}>
          <label htmlFor={passwordId}>Passwort</label>
          <input
            id={passwordId}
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
          <button type="submit" className="primary">
            Weiter
          </button>
        </form>
      ) : (
        <>
          <button type="button" className="primary" onClick={() => void complete(loginWithPasskey)}>
            Mit Passkey bestätigen
          </button>
          <form
            method="post"
            className="mt-6"
            onSubmit={(event) => {
              event.preventDefault();
              void complete(() => reauthenticateWithRecoveryCode(normalizeRecoveryCode(code)));
            }}
          >
            <label htmlFor={codeId}>Ersatzcode</label>
            <input
              id={codeId}
              name="recoveryCode"
              autoComplete="one-time-code"
              maxLength={40}
              value={code}
              onChange={(event) => {
                setCode(event.target.value);
              }}
            />
            <button type="submit">Mit Ersatzcode bestätigen</button>
          </form>
        </>
      )}
    </section>
  );
}
