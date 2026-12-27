/**
 * The page „Export“ (005 US1, US4; contracts/ui.md, Seite „Export“): kind and scope, renewed login,
 * the password once, and the own exports of the last 24 hours with download.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import {
  downloadExport,
  getExportOptions,
  listExports,
  listExportTrustedPersons,
  requestExport,
  type Export,
  type ExportRequest,
  type ExportTrustedPerson,
} from './exportApi';
import { PasswordNotice } from './PasswordNotice';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Interval of the status query while an export is running (contracts/ui.md). */
export const POLL_MILLISECONDS = 5000;

/** Messages per problem code (contracts/ui.md, Meldungen). */
const PROBLEMS: Readonly<Record<string, string>> = {
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  EXPORT_RUNNING: 'Es wird bereits ein Export erzeugt. Bitte warten Sie, bis er fertig ist.',
  USAGE_LIMIT_EXCEEDED: 'Heute wurden bereits 10 Exporte erzeugt. Weitere sind ab morgen möglich.',
  PURPOSE_NOT_CONFIRMED: 'Bitte bestätigen Sie den Zweck des Vollexports.',
  FULL_EXPORT_DISABLED: 'Der Vollexport ist nicht freigegeben.',
  RESTORE_IN_PROGRESS: 'Exporte sind wegen Wartungsarbeiten vorübergehend nicht möglich.',
  VALIDATION_FAILED:
    'Bitte prüfen Sie den Umfang: Vertrauensperson wählen bzw. „von“ und „bis“ als Datum angeben, „von“ nicht nach „bis“, höchstens 30 Jahre.',
  NOT_FOUND: 'Dieser Export ist nicht mehr verfügbar. Bitte erzeugen Sie ihn neu.',
};

/** Message of a failed export. */
const FAILED = 'Der Export ist fehlgeschlagen. Bitte erzeugen Sie ihn neu.';

/** Hint for the period (FR-007, research R7). */
const PERIOD_HINT =
  'Enthalten sind alle Mandate, die an mindestens einem Tag des Zeitraums gültig waren.';

/** Kind of export in the form. */
type Kind = ExportRequest['kind'];

/** Scope type in the form. */
type ScopeType = ExportRequest['scope']['type'];

/**
 * Describes a failed request.
 *
 * @param error the error
 * @returns the German message
 */
export function exportProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const message = PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * Describes the kind of an export.
 *
 * @param kind the kind
 * @returns the German name
 */
function kindText(kind: Export['kind']): string {
  return kind === 'FULL' ? 'Vollexport' : 'Finanzbehörde';
}

/**
 * Describes the scope of an export.
 *
 * @param scope the scope
 * @returns the German description
 */
function scopeText(scope: Export['scope']): string {
  if (scope.type === 'TRUSTED_PERSON') {
    return `Vertrauensperson ${scope.username ?? ''}`.trim();
  }
  if (scope.type === 'PERIOD' && scope.from !== undefined && scope.to !== undefined) {
    return `${formatDate(scope.from)} bis ${formatDate(scope.to)}`;
  }
  return 'Alle Mandate';
}

/**
 * Describes the state of an export.
 *
 * @param item the export
 * @returns the German state
 */
function statusText(item: Export): string {
  switch (item.status) {
    case 'RUNNING':
      return 'wird erzeugt …';
    case 'READY':
      return item.expiresAt === undefined
        ? 'bereit'
        : `bereit bis ${formatDateTime(item.expiresAt)}`;
    case 'FAILED':
      return 'fehlgeschlagen';
    case 'EXPIRED':
      return 'abgelaufen';
  }
}

/**
 * Saves a downloaded file under its name.
 *
 * @param blob the content
 * @param fileName the name
 */
function save(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.append(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

/**
 * The page „Export“.
 *
 * @returns the page
 */
export function ExportPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const ids = { person: useId(), from: useId(), to: useId(), purpose: useId() };
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [fullEnabled, setFullEnabled] = useState(false);
  const [persons, setPersons] = useState<readonly ExportTrustedPerson[]>([]);
  const [exports, setExports] = useState<readonly Export[] | undefined>(undefined);
  const [kind, setKind] = useState<Kind>('TAX_AUDIT');
  const [scopeType, setScopeType] = useState<ScopeType>('ALL');
  const [accountId, setAccountId] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [purpose, setPurpose] = useState(false);
  const [purposeMissing, setPurposeMissing] = useState(false);
  const [password, setPassword] = useState<string | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const running = exports?.some((item) => item.status === 'RUNNING') ?? false;

  useEffect(() => {
    let active = true;
    getExportOptions().then(
      (options) => {
        if (active) {
          setFullEnabled(options.fullExportEnabled);
        }
      },
      () => undefined,
    );
    listExportTrustedPersons().then(
      (found) => {
        if (active) {
          setPersons(found);
        }
      },
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;
    listExports().then(
      (found) => {
        if (active) {
          setExports(found);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(exportProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  useEffect(() => {
    if (!running) {
      return undefined;
    }
    const timer = window.setTimeout(() => {
      setReloads((count) => count + 1);
    }, POLL_MILLISECONDS);
    return () => {
      window.clearTimeout(timer);
    };
  }, [running, exports]);

  /**
   * Shows a failed action; an expired renewed login shows the form again.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (error instanceof ApiProblem && error.code === 'REAUTHENTICATION_REQUIRED') {
      setRenewal('none');
      void refresh();
    }
    setMessage(refused(exportProblemText(error)));
  }

  /**
   * Builds the body from the form.
   *
   * @returns the request
   */
  function body(): ExportRequest {
    if (kind === 'FULL') {
      return { kind, scope: { type: 'ALL' }, purposeConfirmed: purpose };
    }
    if (scopeType === 'TRUSTED_PERSON') {
      return { kind, scope: { type: scopeType, accountId } };
    }
    if (scopeType === 'PERIOD') {
      return { kind, scope: { type: scopeType, from, to } };
    }
    return { kind, scope: { type: 'ALL' } };
  }

  /**
   * Requests the export.
   *
   * @param event the submit event
   */
  async function create(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (kind === 'FULL' && !purpose) {
      setMessage(undefined);
      setPurposeMissing(true);
      return;
    }
    setBusy(true);
    setMessage(undefined);
    try {
      const accepted = await requestExport(body());
      setPassword(accepted.password);
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    } finally {
      setBusy(false);
    }
  }

  /**
   * Downloads the file of an export.
   *
   * @param item the export
   */
  async function download(item: Export): Promise<void> {
    setMessage(undefined);
    try {
      const file = await downloadExport(item.id);
      save(file.blob, file.fileName ?? 'vera-export.zip');
    } catch (error: unknown) {
      failed(error);
      setReloads((count) => count + 1);
    }
  }

  return (
    <section>
      <h1>Export</h1>
      <ResultMessage result={message} />
      {password !== undefined && (
        <PasswordNotice
          password={password}
          onNoted={() => {
            setPassword(undefined);
          }}
        />
      )}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Erzeugen eines Exports bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      <form onSubmit={(event) => void create(event)}>
        <fieldset>
          <legend>Art</legend>
          <label>
            <input
              type="radio"
              name="kind"
              checked={kind === 'TAX_AUDIT'}
              onChange={() => {
                setKind('TAX_AUDIT');
              }}
            />{' '}
            Export für die Finanzbehörde
          </label>
          {fullEnabled && (
            <label>
              <input
                type="radio"
                name="kind"
                checked={kind === 'FULL'}
                onChange={() => {
                  setKind('FULL');
                }}
              />{' '}
              Vollexport für einen Systemwechsel
            </label>
          )}
        </fieldset>
        {kind === 'TAX_AUDIT' ? (
          <fieldset>
            <legend>Umfang</legend>
            <label>
              <input
                type="radio"
                name="scope"
                checked={scopeType === 'ALL'}
                onChange={() => {
                  setScopeType('ALL');
                }}
              />{' '}
              Alle Mandate
            </label>
            <label>
              <input
                type="radio"
                name="scope"
                checked={scopeType === 'TRUSTED_PERSON'}
                onChange={() => {
                  setScopeType('TRUSTED_PERSON');
                }}
              />{' '}
              Mandate einer Vertrauensperson
            </label>
            {scopeType === 'TRUSTED_PERSON' && (
              <p className="field">
                <label htmlFor={ids.person}>Vertrauensperson</label>{' '}
                <select
                  id={ids.person}
                  value={accountId}
                  required
                  onChange={(event) => {
                    setAccountId(event.target.value);
                  }}
                >
                  <option value="">bitte wählen</option>
                  {persons.map((person) => (
                    <option key={person.accountId} value={person.accountId}>
                      {person.username}
                    </option>
                  ))}
                </select>
              </p>
            )}
            <label>
              <input
                type="radio"
                name="scope"
                checked={scopeType === 'PERIOD'}
                onChange={() => {
                  setScopeType('PERIOD');
                }}
              />{' '}
              Zeitraum
            </label>
            {scopeType === 'PERIOD' && (
              <>
                <p className="field">
                  <label htmlFor={ids.from}>von</label>{' '}
                  <input
                    id={ids.from}
                    type="date"
                    required
                    value={from}
                    onChange={(event) => {
                      setFrom(event.target.value);
                    }}
                  />{' '}
                  <label htmlFor={ids.to}>bis</label>{' '}
                  <input
                    id={ids.to}
                    type="date"
                    required
                    value={to}
                    onChange={(event) => {
                      setTo(event.target.value);
                    }}
                  />
                </p>
                <p className="hint">{PERIOD_HINT}</p>
              </>
            )}
          </fieldset>
        ) : (
          <fieldset>
            <legend>Vollexport</legend>
            <p>
              Der Vollexport enthält alle Angaben aller Mandate einschließlich Kontaktdaten und
              Bemerkungen. Er darf nur für den Wechsel in ein anderes System verwendet werden.
            </p>
            <label>
              <input
                type="checkbox"
                checked={purpose}
                aria-invalid={purposeMissing ? true : undefined}
                aria-describedby={purposeMissing ? ids.purpose : undefined}
                onChange={(event) => {
                  setPurpose(event.target.checked);
                  setPurposeMissing(false);
                }}
              />{' '}
              Ich verwende den Vollexport nur für den Systemwechsel.
            </label>
            {purposeMissing && (
              <p id={ids.purpose} className="field-error" role="alert">
                {PROBLEMS.PURPOSE_NOT_CONFIRMED}
              </p>
            )}
          </fieldset>
        )}
        <button type="submit" className="primary" disabled={!renewed || busy}>
          Export erzeugen
        </button>
      </form>
      <p>
        Die Datei ist mit AES-256 verschlüsselt. Öffnen Sie sie z. B. mit 7-Zip und dem Passwort.
        Der Windows-Explorer kann sie nicht öffnen.
      </p>
      <h2>Eigene Exporte der letzten 24 Stunden</h2>
      {exports?.length === 0 && <p>Keine Exporte.</p>}
      {exports !== undefined && exports.length > 0 && (
        <TableScroll label="Tabelle der Exporte">
          <table>
            <thead>
              <tr>
                <th scope="col">Art</th>
                <th scope="col">Umfang</th>
                <th scope="col">erzeugt am</th>
                <th scope="col">Status</th>
                <th scope="col" className="amount">
                  Mandate
                </th>
                <th scope="col">Prüfwert</th>
                <th scope="col">Aktion</th>
              </tr>
            </thead>
            <tbody>
              {exports.map((item) => (
                <tr key={item.id}>
                  <td>{kindText(item.kind)}</td>
                  <td>{scopeText(item.scope)}</td>
                  <td>{formatDateTime(item.requestedAt)}</td>
                  <td>
                    {statusText(item)}
                    {item.status === 'FAILED' && <> – {FAILED}</>}
                  </td>
                  <td className="amount">{item.counts?.mandates ?? ''}</td>
                  <td>
                    {item.sha256 !== undefined && (
                      <span title={item.sha256}>{item.sha256.slice(0, 12)} …</span>
                    )}
                  </td>
                  <td>
                    {item.status === 'READY' && (
                      <button type="button" onClick={() => void download(item)}>
                        Herunterladen
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </section>
  );
}
