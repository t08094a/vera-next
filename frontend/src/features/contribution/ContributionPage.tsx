/**
 * Page `/beitragseinzug` (009 US1 to US3; contracts/ui.md): choose fiscal year, file version and
 * due date, look at the preview with the list of mandates without direct debit, print the list,
 * and create the SEPA file after a renewed login.
 *
 * Only the server decides what is allowed; the page offers what the server sends. A changed
 * creditor identifier or IBAN blocks the file until a second person confirms the check.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { createPortal } from 'react-dom';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import {
  createContributionFile,
  getContribution,
  previewContribution,
  reviewCreditor,
  type ContributionChoice,
  type ContributionListEntry,
  type ContributionOverview,
  type ContributionPreview,
  type ContributionRun,
  type ContributionYear,
  type CreditorNotice,
  type MaskedCreditor,
} from './contributionApi';

/** Messages per problem code (contracts/ui.md, Meldungen). */
const PROBLEMS: Readonly<Record<string, string>> = {
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  NO_CREDITOR:
    'Die Gläubigerdaten fehlen noch. Ein Administrator trägt sie unter „Verwaltung“, „Beitragseinzug“ ein.',
  CREDITOR_NOT_CHECKED:
    'Die Gläubigerdaten wurden geändert. Eine andere Person als die ändernde muss sie zuerst prüfen.',
  FISCAL_YEAR_NOT_ALLOWED: 'Für dieses Wirtschaftsjahr ist keine Datei möglich.',
  NO_PREMIUM_RATE:
    'Für dieses Wirtschaftsjahr ist kein Prämiensatz hinterlegt. Ein Administrator trägt ihn unter „Verwaltung“, „Beitragseinzug“ ein.',
  FORMAT_VERSION_NOT_ALLOWED: 'Diese Version ist für das Wirtschaftsjahr nicht mehr gültig.',
  DUE_DATE_NOT_ALLOWED:
    'Der Fälligkeitstag muss frühestens der zweite Bankgeschäftstag ab heute und höchstens 30 Tage entfernt sein.',
  REPEAT_NOT_CONFIRMED:
    'Für dieses Wirtschaftsjahr gibt es schon eine Datei. Bitte bestätigen Sie, dass Sie eine weitere erzeugen wollen.',
  NO_DEBITS: 'Kein Mandat hat eine Einzugsermächtigung. Es gibt nichts einzuziehen.',
  STALE_VERSION:
    'Die Gläubigerdaten wurden inzwischen erneut geändert. Die Seite wurde neu geladen.',
  RESTORE_IN_PROGRESS: 'Der Beitragseinzug ist wegen Wartungsarbeiten vorübergehend nicht möglich.',
  VALIDATION_FAILED: 'Bitte Wirtschaftsjahr, Version und Fälligkeitstag angeben.',
};

/** Reasons why a mandate is on the list for invoicing. */
const REASONS: Readonly<Record<ContributionListEntry['reason'], string>> = {
  NO_DIRECT_DEBIT: 'keine Einzugsermächtigung',
  INVALID_BANK_ACCOUNT: 'Bankverbindung unvollständig',
  ZERO_AMOUNT: 'Beitrag 0,00 €',
};

/**
 * Describes a failed request.
 *
 * @param error the error
 * @returns the German message
 */
export function contributionProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const message = PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * Shows a rate in per mille with a decimal comma.
 *
 * @param perMille for example `0.6`
 * @returns for example „0,6 ‰“
 */
export function formatPerMille(perMille: string): string {
  return `${perMille.replace('.', ',')} ‰`;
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
 * The creditor in one line.
 *
 * @param creditor the masked creditor
 * @returns name, identifier and masked IBAN
 */
function creditorText(creditor: MaskedCreditor): string {
  const bic = creditor.bic === null ? '' : `, BIC ${creditor.bic}`;
  return `${creditor.name}, Gläubiger-ID ${creditor.id}, IBAN ${creditor.iban}${bic}`;
}

/**
 * The page „Beitragseinzug“.
 *
 * @returns the page
 */
export function ContributionPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const ids = { year: useId(), due: useId(), repeat: useId() };
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [overview, setOverview] = useState<ContributionOverview | undefined>(undefined);
  const [yearStart, setYearStart] = useState('');
  const [version, setVersion] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [preview, setPreview] = useState<ContributionPreview | undefined>(undefined);
  const [confirmRepeat, setConfirmRepeat] = useState(false);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const year = overview?.fiscalYears.find((candidate) => candidate.start === yearStart);
  const creditor = overview?.creditor ?? null;
  const notice = overview?.creditorNotice ?? null;
  const blocked = creditor === null || overview?.creditorChecked !== true;

  useEffect(() => {
    let active = true;
    getContribution().then(
      (loaded) => {
        if (!active) {
          return;
        }
        setOverview(loaded);
        const running = loaded.fiscalYears[0];
        setYearStart((current) => current || (running?.start ?? ''));
        setVersion((current) => current || (running?.formatVersions[0] ?? ''));
        setDueDate((current) => current || loaded.earliestDueDate);
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(contributionProblemText(error));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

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
    if (error instanceof ApiProblem && error.status === 409) {
      setReloads((count) => count + 1);
    }
    setMessage(contributionProblemText(error));
  }

  /**
   * Chooses another fiscal year; the newest version of that year is preselected.
   *
   * @param start the first day of the year
   */
  function chooseYear(start: string): void {
    setYearStart(start);
    const chosen = overview?.fiscalYears.find((candidate) => candidate.start === start);
    setVersion(chosen?.formatVersions[0] ?? '');
    setPreview(undefined);
    setConfirmRepeat(false);
  }

  /**
   * The choice of the form.
   *
   * @returns the request body
   */
  function choice(): ContributionChoice {
    return { fiscalYear: yearStart, formatVersion: version, dueDate, confirmRepeat };
  }

  /**
   * Loads the preview.
   *
   * @param event the submit event
   */
  async function showPreview(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setBusy(true);
    setMessage(undefined);
    try {
      setPreview(await previewContribution(choice()));
      setConfirmRepeat(false);
    } catch (error: unknown) {
      setPreview(undefined);
      failed(error);
    } finally {
      setBusy(false);
    }
  }

  /** Creates and saves the file. */
  async function create(): Promise<void> {
    setBusy(true);
    setMessage(undefined);
    try {
      const file = await createContributionFile(choice());
      save(file.blob, file.fileName ?? 'beitragseinzug.xml');
      setMessage(
        'Die Datei wurde erzeugt und heruntergeladen. Bitte reichen Sie sie über das Online-Banking ein. VERA speichert die Datei nicht.',
      );
      setPreview(undefined);
      setConfirmRepeat(false);
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    } finally {
      setBusy(false);
    }
  }

  /**
   * Confirms the check of changed creditor details.
   *
   * @param notice the notice shown
   */
  async function confirm(notice: CreditorNotice): Promise<void> {
    setMessage(undefined);
    try {
      await reviewCreditor(notice.creditorVersion);
      setMessage('Danke. Die Prüfung der Gläubigerdaten ist bestätigt.');
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    }
  }

  return (
    <section>
      <h1>Beitragseinzug</h1>
      <p>
        Hier erzeugen Sie die SEPA-Lastschriftdatei für den Jahresbeitrag. Eingezogen wird bei allen
        laufenden Mandaten mit Einzugsermächtigung. Der Beitrag ist die Gesamtsumme neu am Tag der
        Erzeugung, aufgerundet auf volle 1.000 €, mal Prämiensatz des Wirtschaftsjahres. Mandate
        ohne Einzugsermächtigung stehen mit ihrem Beitrag auf einer Liste für die Rechnung.
      </p>
      {message !== undefined && <p role="status">{message}</p>}
      {notice !== null && (
        <CreditorNoticeBox notice={notice} onConfirm={(shown) => void confirm(shown)} />
      )}
      {overview !== undefined && creditor === null && (
        <p className="notice">{PROBLEMS.NO_CREDITOR}</p>
      )}
      {creditor !== null && overview?.creditorChecked === false && notice === null && (
        <p className="notice">
          Die Gläubigerdaten wurden von Ihnen geändert. Eine andere Person mit der Rolle
          Administrator oder Lastschrift muss sie prüfen, bevor eine Datei erzeugt werden kann.
        </p>
      )}
      {creditor !== null && (
        <p>
          Gläubiger: {creditorText(creditor)}. Verwendungszweck zum Beispiel: „
          {overview?.remittanceExample}“.
        </p>
      )}
      {overview !== undefined && (
        <form onSubmit={(event) => void showPreview(event)}>
          <p>
            <label htmlFor={ids.year}>Wirtschaftsjahr</label>{' '}
            <select
              id={ids.year}
              value={yearStart}
              onChange={(event) => {
                chooseYear(event.target.value);
              }}
            >
              {overview.fiscalYears.map((option) => (
                <option key={option.start} value={option.start}>
                  {yearText(option)}
                </option>
              ))}
            </select>
          </p>
          {year !== undefined && <YearDetails year={year} />}
          <fieldset>
            <legend>Version der Datei</legend>
            {year?.formatVersions.length === 0 && (
              <p>Für dieses Wirtschaftsjahr ist heute keine Version gültig.</p>
            )}
            {year?.formatVersions.map((code, index) => (
              <label key={code}>
                <input
                  type="radio"
                  name="formatVersion"
                  value={code}
                  checked={version === code}
                  onChange={() => {
                    setVersion(code);
                    setPreview(undefined);
                  }}
                />{' '}
                {code}
                {index === 0 ? ' (neueste)' : ''}
              </label>
            ))}
            <p className="hint">
              Ihre Bank nennt die Versionen, die sie annimmt. Im Zweifel die neueste wählen.
            </p>
          </fieldset>
          <p>
            <label htmlFor={ids.due}>Fälligkeitstag</label>{' '}
            <input
              id={ids.due}
              type="date"
              required
              min={overview.earliestDueDate}
              max={overview.latestDueDate}
              value={dueDate}
              onChange={(event) => {
                setDueDate(event.target.value);
                setPreview(undefined);
              }}
            />
          </p>
          <p className="hint">
            Frühestens {formatDate(overview.earliestDueDate)} (zweiter Bankgeschäftstag ab heute),
            spätestens {formatDate(overview.latestDueDate)}. Die Bank zieht am Fälligkeitstag ein.
          </p>
          <button type="submit" disabled={blocked || busy || version === '' || dueDate === ''}>
            Vorschau anzeigen
          </button>
        </form>
      )}
      {preview !== undefined && (
        <PreviewBox
          preview={preview}
          ids={ids}
          confirmRepeat={confirmRepeat}
          onConfirmRepeat={setConfirmRepeat}
        />
      )}
      {preview !== undefined && (
        <>
          <Renewal
            renewal={renewal}
            until={until}
            purpose="Vor dem Erzeugen der Datei bitte erneut mit Passwort und Passkey anmelden."
            onPassword={() => {
              setRenewal('password');
            }}
            onComplete={async () => {
              setRenewal('complete');
              await refresh();
            }}
          />
          <button
            type="button"
            disabled={!renewed || busy || (preview.previousRuns.length > 0 && !confirmRepeat)}
            onClick={() => void create()}
          >
            Datei erzeugen und herunterladen
          </button>
        </>
      )}
      {year !== undefined && year.runs.length > 0 && <Runs year={year} />}
    </section>
  );
}

/**
 * The name of a fiscal year in the choice.
 *
 * @param year the year
 * @returns for example „2026 (01.01.2026 bis 31.12.2026)“
 */
function yearText(year: ContributionYear): string {
  return `${year.label} (${formatDate(year.start)} bis ${formatDate(year.end)})`;
}

/**
 * Rate and created files of the chosen year.
 *
 * @param props the properties
 * @param props.year the year
 * @returns the details
 */
function YearDetails({ year }: { readonly year: ContributionYear }): React.JSX.Element {
  return (
    <p className="hint">
      {year.premiumRate === null
        ? 'Für dieses Wirtschaftsjahr ist kein Prämiensatz hinterlegt.'
        : `Prämiensatz ${formatPerMille(year.premiumRate.perMille)} der aufgerundeten Gesamtsumme neu${
            year.premiumRate.note === null ? '' : ` (${year.premiumRate.note})`
          }.`}{' '}
      {year.runs.length > 0 &&
        `Für dieses Wirtschaftsjahr wurde bereits ${String(year.runs.length)}-mal eine Datei erzeugt.`}
    </p>
  );
}

/**
 * The notice on changed creditor details with the button to confirm the check.
 *
 * @param props the properties
 * @param props.notice the notice
 * @param props.onConfirm called with the notice when the check is confirmed
 * @returns the notice
 */
export function CreditorNoticeBox({
  notice,
  onConfirm,
}: {
  readonly notice: CreditorNotice;
  readonly onConfirm: (notice: CreditorNotice) => void;
}): React.JSX.Element {
  return (
    <section aria-label="Geänderte Gläubigerdaten" className="notice">
      <p>
        Die Gläubigerdaten wurden
        {notice.changedAt === null ? '' : ` am ${formatDateTime(notice.changedAt)}`}
        {notice.changedBy === null ? '' : ` von ${notice.changedBy}`} geändert. Bitte prüfen Sie sie
        mit einer zweiten Quelle, zum Beispiel dem Kontoauszug oder dem Schreiben der Bundesbank.
        Bis eine andere Person als die ändernde bestätigt, ist keine Datei möglich.
      </p>
      <dl>
        <dt>bisher</dt>
        <dd>{notice.before === null ? 'keine' : creditorText(notice.before)}</dd>
        <dt>neu</dt>
        <dd>{notice.after === null ? 'keine' : creditorText(notice.after)}</dd>
      </dl>
      <button
        type="button"
        onClick={() => {
          onConfirm(notice);
        }}
      >
        Geprüft: Die neuen Gläubigerdaten stimmen
      </button>
    </section>
  );
}

/**
 * The preview with sums, repeat warning and list.
 *
 * @param props the properties
 * @param props.preview the preview
 * @param props.ids the IDs of the form
 * @param props.ids.repeat ID of the confirmation of a repeat
 * @param props.confirmRepeat whether a repeat is confirmed
 * @param props.onConfirmRepeat called when the confirmation changes
 * @returns the preview
 */
function PreviewBox({
  preview,
  ids,
  confirmRepeat,
  onConfirmRepeat,
}: {
  readonly preview: ContributionPreview;
  readonly ids: { readonly repeat: string };
  readonly confirmRepeat: boolean;
  readonly onConfirmRepeat: (confirmed: boolean) => void;
}): React.JSX.Element {
  const last = preview.previousRuns[0];
  return (
    <section aria-label="Vorschau">
      <h2>Vorschau Wirtschaftsjahr {preview.fiscalYear.label}</h2>
      <dl>
        <dt>Lastschriften</dt>
        <dd>
          {preview.debitCount} Mandate, zusammen {formatAmount(preview.debitSum)} €
        </dd>
        <dt>Liste für die Rechnung</dt>
        <dd>
          {preview.listCount} Mandate, zusammen {formatAmount(preview.listSum)} €
        </dd>
        <dt>Prämiensatz</dt>
        <dd>{formatPerMille(preview.premiumRate.perMille)}</dd>
        <dt>Version und Fälligkeit</dt>
        <dd>
          {preview.formatVersion}, fällig am {formatDate(preview.dueDate)}
        </dd>
      </dl>
      {preview.changedNames > 0 && (
        <p className="hint">
          {preview.changedNames} Namen von Kontoinhabern enthalten Zeichen, die SEPA nicht erlaubt.
          Sie werden in der Datei umgeschrieben, zum Beispiel ä zu ae.
        </p>
      )}
      {last !== undefined && (
        <div className="notice">
          <p>
            Achtung: Für das Wirtschaftsjahr {preview.fiscalYear.label} wurde bereits am{' '}
            {formatDateTime(last.createdAt)} von {last.createdBy} eine Datei erzeugt (
            {last.debitCount} Lastschriften, {formatAmount(last.debitSum)} €). Wird auch die neue
            Datei eingereicht, wird der Beitrag doppelt eingezogen.
          </p>
          <input
            id={ids.repeat}
            type="checkbox"
            checked={confirmRepeat}
            onChange={(event) => {
              onConfirmRepeat(event.target.checked);
            }}
          />{' '}
          <label htmlFor={ids.repeat}>
            Ich will trotzdem eine weitere Datei erzeugen, zum Beispiel weil die erste nicht
            eingereicht wurde.
          </label>
        </div>
      )}
      <h3>Mandate ohne Lastschrift</h3>
      {preview.list.length === 0 ? (
        <p>Keine. Alle laufenden Mandate werden eingezogen.</p>
      ) : (
        <>
          <div className="table-scroll">
            <ListTable list={preview.list} />
          </div>
          <button
            type="button"
            onClick={() => {
              window.print();
            }}
          >
            Liste drucken / als PDF sichern
          </button>
          {createPortal(<ListSheet preview={preview} />, document.body)}
        </>
      )}
    </section>
  );
}

/**
 * The table of mandates without direct debit.
 *
 * @param props the properties
 * @param props.list the entries
 * @returns the table
 */
function ListTable({
  list,
}: {
  readonly list: readonly ContributionListEntry[];
}): React.JSX.Element {
  return (
    <table>
      <thead>
        <tr>
          <th scope="col">Mandat</th>
          <th scope="col">Versicherungsnehmer</th>
          <th scope="col">Anschrift</th>
          <th scope="col">Gesamtsumme neu</th>
          <th scope="col">Beitrag</th>
          <th scope="col">Grund</th>
        </tr>
      </thead>
      <tbody>
        {list.map((entry) => (
          <tr key={entry.mandateNumber}>
            <td>{entry.mandateNumber}</td>
            <td>{entry.policyholder}</td>
            <td>
              {entry.street} {entry.houseNumber}, {entry.postalCode} {entry.city}
            </td>
            <td>{formatAmount(entry.totalInsuredSum)} €</td>
            <td>{formatAmount(entry.contribution)} €</td>
            <td>{REASONS[entry.reason]}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/**
 * The list for printing; hidden on screen by print.css.
 *
 * @param props the properties
 * @param props.preview the preview
 * @returns the sheet
 */
function ListSheet({ preview }: { readonly preview: ContributionPreview }): React.JSX.Element {
  return (
    <article className="print-sheet" aria-hidden="true">
      <h1>Beitrag {preview.fiscalYear.label}: Mandate ohne Lastschrift</h1>
      <p>
        Prämiensatz {formatPerMille(preview.premiumRate.perMille)} der auf volle 1.000 €
        aufgerundeten Gesamtsumme neu. {preview.listCount} Mandate, zusammen{' '}
        {formatAmount(preview.listSum)} €.
      </p>
      <ListTable list={preview.list} />
    </article>
  );
}

/**
 * The files created for the chosen year.
 *
 * @param props the properties
 * @param props.year the year
 * @returns the table
 */
function Runs({ year }: { readonly year: ContributionYear }): React.JSX.Element {
  return (
    <>
      <h2>Erzeugte Dateien {year.label}</h2>
      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              <th scope="col">erzeugt am</th>
              <th scope="col">von</th>
              <th scope="col">Version</th>
              <th scope="col">fällig am</th>
              <th scope="col">Lastschriften</th>
              <th scope="col">Summe</th>
              <th scope="col">Prüfwert</th>
            </tr>
          </thead>
          <tbody>
            {year.runs.map((run: ContributionRun) => (
              <tr key={run.sha256 + run.createdAt}>
                <td>{formatDateTime(run.createdAt)}</td>
                <td>{run.createdBy}</td>
                <td>{run.formatVersion}</td>
                <td>{formatDate(run.dueDate)}</td>
                <td>{run.debitCount}</td>
                <td>{formatAmount(run.debitSum)} €</td>
                <td>
                  <span title={run.sha256}>{run.sha256.slice(0, 12)} …</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
