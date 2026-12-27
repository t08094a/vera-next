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
import { passwordRejection } from './messages';
import { groupRecoveryCode } from './PasskeyEnrollmentPage';
import {
  changePassword,
  endOtherSessions,
  endSession,
  getAccessHistory,
  listPasskeys,
  listSessions,
  regenerateRecoveryCodes,
  removePasskey,
  type AccessHistory,
  type Passkey,
  type SessionEntry,
} from './accountApi';
import { registerPasskey, supportsPasskeys } from './webauthn';
import { useSession } from '../../app/SessionContext';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from './Renewal';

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

/** A password that the server refused, with the reason for its field (031 FR-009). */
interface PasswordRefusal {
  /** The field, named as by the server. */
  readonly field: 'currentPassword' | 'newPassword';
  /** The German message. */
  readonly text: string;
}

/**
 * Finds the field of a refused password change.
 *
 * @param error the error
 * @returns field and message, or undefined if the error belongs to no password field
 */
function passwordRefusal(error: unknown): PasswordRefusal | undefined {
  const problem = error instanceof ApiProblem ? error.fieldErrors[0] : undefined;
  if (problem?.field === 'currentPassword') {
    return { field: problem.field, text: 'Das aktuelle Passwort stimmt nicht.' };
  }
  if (problem?.field === 'newPassword') {
    const text =
      problem.code === 'SAME_AS_CURRENT_PASSWORD'
        ? 'Das neue Passwort muss sich vom aktuellen unterscheiden.'
        : passwordRejection(problem.code);
    return { field: problem.field, text };
  }
  return undefined;
}

/**
 * Describes a failed request.
 *
 * @param error the error
 * @returns the German message
 */
function problemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const message = PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * The account page.
 *
 * @returns the page
 */
export function AccountPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [passkeys, setPasskeys] = useState<readonly Passkey[] | undefined>(undefined);
  const [sessions, setSessions] = useState<readonly SessionEntry[] | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [refusal, setRefusal] = useState<PasswordRefusal | undefined>(undefined);
  const [offerEndOthers, setOfferEndOthers] = useState(false);
  const [codes, setCodes] = useState<readonly string[] | undefined>(undefined);
  const [reloads, setReloads] = useState(0);
  const [history, setHistory] = useState<AccessHistory | undefined>(undefined);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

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
          setMessage(refused(problemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  useEffect(() => {
    let active = true;
    // The history only informs; without it the page stays usable.
    getAccessHistory().then(
      (found) => {
        if (active) {
          setHistory(found);
        }
      },
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Runs an action, shows its outcome and reloads the lists.
   *
   * @param action the action
   * @param done message after success
   * @param offer whether ending the other sessions is offered afterwards
   */
  async function run(action: () => Promise<unknown>, done: string, offer = false): Promise<void> {
    setMessage(undefined);
    setRefusal(undefined);
    try {
      await action();
      setMessage(succeeded(done));
      setOfferEndOthers(offer);
      setReloads((count) => count + 1);
      await refresh();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'REAUTHENTICATION_REQUIRED') {
        setRenewal('none');
        void refresh();
      }
      const found = passwordRefusal(error);
      setRefusal(found);
      if (found === undefined) {
        setMessage(refused(problemText(error)));
      }
    }
  }

  const onlyPasskey = passkeys?.length === 1;
  return (
    <section>
      <h1>Zugang verwalten</h1>
      <ResultMessage result={message} />
      {offerEndOthers && (
        <div className="notice">
          <p>Haben Sie den Verdacht, dass jemand anderes angemeldet ist?</p>
          <button
            type="button"
            onClick={() => void run(endOtherSessions, 'Alle anderen Sitzungen wurden beendet.')}
          >
            Andere Sitzungen beenden
          </button>
        </div>
      )}
      <Renewal
        renewal={renewal}
        until={until}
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
        refusal={refusal}
        onSubmit={(current, next) =>
          run(() => changePassword(current, next), 'Das Passwort wurde geändert.', true)
        }
      />
      <section aria-labelledby="passkeys-title" className="box">
        <h2 id="passkeys-title">Passkeys</h2>
        <ul>
          {(passkeys ?? []).map((passkey) => (
            <li key={passkey.credentialId}>
              <strong>{passkey.label}</strong>, angelegt am {formatDateTime(passkey.createdAt)}
              {passkey.lastUsedAt !== null && passkey.lastUsedAt !== undefined
                ? `, zuletzt verwendet am ${formatDateTime(passkey.lastUsedAt)}`
                : ''}{' '}
              {!onlyPasskey && (
                <button
                  type="button"
                  className="danger"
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
      <section aria-labelledby="codes-title" className="box">
        <h2 id="codes-title">Ersatzcodes</h2>
        <p>Neue Ersatzcodes machen alle bisherigen ungültig.</p>
        <button
          type="button"
          className="danger"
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
      <section aria-labelledby="sessions-title" className="box">
        <h2 id="sessions-title">Sitzungen</h2>
        <p className="hint">Zum Beenden genügt die erneute Eingabe des Passworts.</p>
        <ul>
          {(sessions ?? []).map((session) => (
            <li key={session.sessionRef}>
              {session.current ? 'Diese Sitzung' : 'Andere Sitzung'}, zuletzt aktiv{' '}
              {formatDateTime(session.lastAccessAt)}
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
      {history !== undefined && <AccessHistorySection history={history} />}
    </section>
  );
}

/**
 * The section "Verlauf Ihres Zugangs": last reset and last lock period, without note and actor
 * (003 FR-020, contracts/ui.md: Routen).
 *
 * @param props the properties
 * @param props.history the history of the server
 * @returns the section
 */
function AccessHistorySection({ history }: { readonly history: AccessHistory }): React.JSX.Element {
  const lastResetAt = history.lastResetAt ?? null;
  const lastLock = history.lastLock ?? null;
  return (
    <section aria-labelledby="history-title" className="box">
      <h2 id="history-title">Verlauf Ihres Zugangs</h2>
      <p>Letzte Neueinrichtung: {lastResetAt === null ? 'keine' : formatDateTime(lastResetAt)}</p>
      <p>
        Letzter Sperrzeitraum:{' '}
        {lastLock === null
          ? 'keiner'
          : `${formatDateTime(lastLock.lockedAt)} bis ${formatDateTime(lastLock.unlockedAt)}`}
      </p>
      <p className="hint">
        Wurde Ihr Zugang ohne Ihr Wissen neu eingerichtet oder gesperrt, wenden Sie sich bitte an
        Ihren Administrator.
      </p>
    </section>
  );
}

/** Properties of {@link PasswordChange}. */
interface PasswordChangeProps {
  readonly enabled: boolean;
  readonly username: string;
  readonly refusal: PasswordRefusal | undefined;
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
   * The mark of a field that the server refused.
   *
   * @param field the field
   * @param id the ID of its input
   * @returns the attributes of the input
   */
  function mark(
    field: PasswordRefusal['field'],
    id: string,
  ): Pick<React.AriaAttributes, 'aria-invalid' | 'aria-describedby'> {
    return props.refusal?.field === field
      ? { 'aria-invalid': true, 'aria-describedby': `${id}-error` }
      : {};
  }

  /**
   * The reason below a field that the server refused.
   *
   * @param field the field
   * @param id the ID of its input
   * @returns the reason, or nothing
   */
  function reason(field: PasswordRefusal['field'], id: string): React.JSX.Element | null {
    return props.refusal?.field === field ? (
      <p id={`${id}-error`} className="field-error" role="alert">
        {props.refusal.text}
      </p>
    ) : null;
  }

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
    <section aria-labelledby="password-title" className="box">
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
        <div className="field">
          <label htmlFor={currentId}>Aktuelles Passwort</label>
          <input
            id={currentId}
            name="current-password"
            type="password"
            autoComplete="current-password"
            required
            maxLength={128}
            {...mark('currentPassword', currentId)}
            value={current}
            onChange={(event) => {
              setCurrent(event.target.value);
            }}
          />
          {reason('currentPassword', currentId)}
        </div>
        <div className="field">
          <label htmlFor={nextId}>Neues Passwort</label>
          <input
            id={nextId}
            name="new-password"
            type="password"
            autoComplete="new-password"
            required
            minLength={15}
            maxLength={128}
            {...mark('newPassword', nextId)}
            value={next}
            onChange={(event) => {
              setNext(event.target.value);
            }}
          />
          {reason('newPassword', nextId)}
        </div>
        <button type="submit" className="primary" disabled={!props.enabled}>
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
    <div className="field">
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
