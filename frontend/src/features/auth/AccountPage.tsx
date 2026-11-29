/**
 * Page `/konto`: management of the own access (US6, FR-049 to FR-052; contracts/ui.md: Zugang
 * verwalten).
 *
 * Changes of password, passkeys and recovery codes need a renewed login with both factors (valid
 * 5 minutes); ending sessions needs at least the password. After a change of password or
 * passkeys the page offers to end the other sessions. The last passkey has no remove button.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { passwordRejection, LOGIN_FAILED } from './messages';
import { groupRecoveryCode } from './PasskeyEnrollmentPage';
import { normalizeRecoveryCode } from './SecondFactorPage';
import {
  changePassword,
  endOtherSessions,
  endSession,
  listPasskeys,
  listSessions,
  reauthenticate,
  reauthenticateWithRecoveryCode,
  regenerateRecoveryCodes,
  removePasskey,
  type Passkey,
  type SessionEntry,
} from './accountApi';
import { loginWithPasskey, registerPasskey, supportsPasskeys } from './webauthn';
import { useSession } from '../../app/SessionContext';

/** Progress of the renewed login. */
type Renewal = 'none' | 'password' | 'complete';

/** Messages of failed requests. */
const PROBLEMS: Readonly<Record<string, string>> = {
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  LAST_PASSKEY: 'Der letzte Passkey kann nicht entfernt werden.',
  NOT_FOUND: 'Nicht gefunden. Bitte die Seite neu laden.',
  PASSWORD_CHECK_UNAVAILABLE:
    'Das Passwort kann gerade nicht geprüft werden. Bitte später erneut versuchen.',
  SECURITY_EVENT_NOT_RECORDED: 'Die Änderung konnte nicht protokolliert werden und unterbleibt.',
};

/**
 * Describes a failed request.
 *
 * @param error the error
 * @returns the German message
 */
function problemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors[0];
    if (field?.field === 'currentPassword') {
      return 'Das aktuelle Passwort stimmt nicht.';
    }
    if (field?.field === 'newPassword') {
      return field.code === 'SAME_AS_CURRENT_PASSWORD'
        ? 'Das neue Passwort muss sich vom aktuellen unterscheiden.'
        : passwordRejection(field.code);
    }
    const message = PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * Formats a time in German.
 *
 * @param iso the time of the server
 * @returns date and time in Europe/Berlin
 */
function formatTime(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * The account page.
 *
 * @returns the page
 */
export function AccountPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<Renewal>('none');
  const [passkeys, setPasskeys] = useState<readonly Passkey[] | undefined>(undefined);
  const [sessions, setSessions] = useState<readonly SessionEntry[] | undefined>(undefined);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [offerEndOthers, setOfferEndOthers] = useState(false);
  const [codes, setCodes] = useState<readonly string[] | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const until = state?.reauthenticatedUntil;
  const renewed = renewal === 'complete' || (until !== undefined && until !== null);

  useEffect(() => {
    let active = true;
    Promise.all([listPasskeys(), listSessions()]).then(
      ([foundPasskeys, foundSessions]) => {
        if (active) {
          setPasskeys(foundPasskeys);
          setSessions(foundSessions);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(problemText(error));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Runs an action, shows its outcome and reloads the lists.
   *
   * @param action the action
   * @param done message after success
   * @param offer whether ending the other sessions is offered afterwards
   */
  async function run(action: () => Promise<unknown>, done: string, offer = false): Promise<void> {
    setMessage(undefined);
    try {
      await action();
      setMessage(done);
      setOfferEndOthers(offer);
      setReloads((count) => count + 1);
      await refresh();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'REAUTHENTICATION_REQUIRED') {
        setRenewal('none');
      }
      setMessage(problemText(error));
    }
  }

  const onlyPasskey = passkeys?.length === 1;
  return (
    <section>
      <h1>Zugang verwalten</h1>
      {message !== undefined && <p role="status">{message}</p>}
      {offerEndOthers && (
        <p>
          Haben Sie den Verdacht, dass jemand anderes angemeldet ist?{' '}
          <button
            type="button"
            onClick={() => void run(endOtherSessions, 'Alle anderen Sitzungen wurden beendet.')}
          >
            Andere Sitzungen beenden
          </button>
        </p>
      )}
      <Renewal
        renewal={renewal}
        until={until ?? undefined}
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      <PasswordChange
        enabled={renewed}
        username={state?.username ?? ''}
        onSubmit={(current, next) =>
          run(() => changePassword(current, next), 'Das Passwort wurde geändert.', true)
        }
      />
      <section aria-labelledby="passkeys-title">
        <h2 id="passkeys-title">Passkeys</h2>
        <ul>
          {(passkeys ?? []).map((passkey) => (
            <li key={passkey.credentialId}>
              <strong>{passkey.label}</strong>, angelegt am {formatTime(passkey.createdAt)}
              {passkey.lastUsedAt !== null && passkey.lastUsedAt !== undefined
                ? `, zuletzt verwendet am ${formatTime(passkey.lastUsedAt)}`
                : ''}{' '}
              {!onlyPasskey && (
                <button
                  type="button"
                  disabled={!renewed}
                  onClick={() =>
                    void run(
                      () => removePasskey(passkey.credentialId),
                      'Der Passkey wurde entfernt.',
                      true,
                    )
                  }
                >
                  Entfernen
                </button>
              )}
            </li>
          ))}
        </ul>
        {onlyPasskey && <p className="hint">Der letzte Passkey kann nicht entfernt werden.</p>}
        <AddPasskey
          enabled={renewed && supportsPasskeys()}
          onAdd={(label) =>
            run(() => registerPasskey(label), 'Der Passkey wurde hinzugefügt.', true)
          }
        />
      </section>
      <section aria-labelledby="codes-title">
        <h2 id="codes-title">Ersatzcodes</h2>
        <p>Neue Ersatzcodes machen alle bisherigen ungültig.</p>
        <button
          type="button"
          disabled={!renewed}
          onClick={() =>
            void run(async () => {
              setCodes(await regenerateRecoveryCodes());
            }, 'Neue Ersatzcodes wurden erzeugt. Sie werden nur jetzt angezeigt.')
          }
        >
          Neue Ersatzcodes erzeugen
        </button>
        {codes !== undefined && (
          <ol className="recovery-codes">
            {codes.map((code) => (
              <li key={code}>
                <code>{groupRecoveryCode(code)}</code>
              </li>
            ))}
          </ol>
        )}
      </section>
      <section aria-labelledby="sessions-title">
        <h2 id="sessions-title">Sitzungen</h2>
        <p className="hint">Zum Beenden genügt die erneute Eingabe des Passworts.</p>
        <ul>
          {(sessions ?? []).map((session) => (
            <li key={session.sessionRef}>
              {session.current ? 'Diese Sitzung' : 'Andere Sitzung'}, zuletzt aktiv{' '}
              {formatTime(session.lastAccessAt)}
              {session.userAgent === undefined ? '' : `, ${session.userAgent}`}{' '}
              {!session.current && (
                <button
                  type="button"
                  onClick={() =>
                    void run(() => endSession(session.sessionRef), 'Die Sitzung wurde beendet.')
                  }
                >
                  Beenden
                </button>
              )}
            </li>
          ))}
        </ul>
        {(sessions ?? []).some((session) => !session.current) && (
          <button
            type="button"
            onClick={() => void run(endOtherSessions, 'Alle anderen Sitzungen wurden beendet.')}
          >
            Alle anderen Sitzungen beenden
          </button>
        )}
      </section>
    </section>
  );
}

/** Properties of {@link Renewal}. */
interface RenewalProps {
  readonly renewal: Renewal;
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
function Renewal(props: RenewalProps): React.JSX.Element {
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
      <p className="renewal">
        Erneut angemeldet bis {formatTime(props.until)}. Änderungen sind bis dahin möglich.
      </p>
    );
  }
  return (
    <section aria-labelledby="renewal-title">
      <h2 id="renewal-title">Erneut anmelden</h2>
      <p>
        Vor Änderungen an Passwort, Passkeys oder Ersatzcodes bitte erneut mit Passwort und Passkey
        anmelden.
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
          <button type="submit">Weiter</button>
        </form>
      ) : (
        <>
          <button type="button" onClick={() => void complete(loginWithPasskey)}>
            Mit Passkey bestätigen
          </button>
          <form
            method="post"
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

/** Properties of {@link PasswordChange}. */
interface PasswordChangeProps {
  readonly enabled: boolean;
  readonly username: string;
  readonly onSubmit: (current: string, next: string) => Promise<void>;
}

/**
 * The form of the password change; a real form for password managers (FR-008).
 *
 * @param props the properties
 * @returns the section
 */
function PasswordChange(props: PasswordChangeProps): React.JSX.Element {
  const currentId = useId();
  const nextId = useId();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');

  /**
   * Sends the change.
   *
   * @param event the submit event
   */
  async function submit(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    await props.onSubmit(current, next);
    setCurrent('');
    setNext('');
  }

  return (
    <section aria-labelledby="password-title">
      <h2 id="password-title">Passwort ändern</h2>
      <form method="post" onSubmit={(event) => void submit(event)}>
        <input
          type="text"
          name="username"
          autoComplete="username"
          value={props.username}
          readOnly
          hidden
        />
        <label htmlFor={currentId}>Aktuelles Passwort</label>
        <input
          id={currentId}
          name="current-password"
          type="password"
          autoComplete="current-password"
          required
          maxLength={128}
          value={current}
          onChange={(event) => {
            setCurrent(event.target.value);
          }}
        />
        <label htmlFor={nextId}>Neues Passwort</label>
        <input
          id={nextId}
          name="new-password"
          type="password"
          autoComplete="new-password"
          required
          minLength={15}
          maxLength={128}
          value={next}
          onChange={(event) => {
            setNext(event.target.value);
          }}
        />
        <button type="submit" disabled={!props.enabled}>
          Passwort ändern
        </button>
      </form>
    </section>
  );
}

/** Properties of {@link AddPasskey}. */
interface AddPasskeyProps {
  readonly enabled: boolean;
  readonly onAdd: (label: string) => Promise<void>;
}

/**
 * Adding a passkey with a name.
 *
 * @param props the properties
 * @returns the form
 */
function AddPasskey(props: AddPasskeyProps): React.JSX.Element {
  const labelId = useId();
  const [label, setLabel] = useState('Weiteres Gerät');
  return (
    <div>
      <label htmlFor={labelId}>Name des neuen Passkeys</label>
      <input
        id={labelId}
        autoComplete="off"
        maxLength={100}
        value={label}
        onChange={(event) => {
          setLabel(event.target.value);
        }}
      />
      <button type="button" disabled={!props.enabled} onClick={() => void props.onAdd(label)}>
        Passkey hinzufügen
      </button>
    </div>
  );
}
