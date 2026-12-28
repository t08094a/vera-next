/**
 * Page `/beitragseinzug` (009 US1 to US3, 027 US1 and US2; contracts/ui.md): choose the day whose
 * state counts, file version and due date, look at the preview with the list of mandates without direct debit, print the list,
 * and create the SEPA file after a renewed login.
 *
 * Only the server decides what is allowed; the page offers what the server sends. A changed
 * creditor identifier or IBAN blocks the file until a second person confirms the check.
 */
import { useEffect, useId, useRef, useState, type SyntheticEvent } from 'react';
import { createPortal, flushSync } from 'react-dom';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { formatPerMille } from '../../shared/format/perMille';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import {
  createContributionFile,
  getContribution,
  previewContribution,
  reviewCreditor,
  type ContributionListEntry,
  type ContributionOverview,
  type ContributionPreview,
  type ContributionRun,
  type ContributionYear,
  type CreditorNotice,
  type MaskedCreditor,
} from './contributionApi';
import { PrintMark } from './PrintMark';
import { RaisedList, RaisedSheet } from './RaisedList';
import { ReferenceDateChoice } from './ReferenceDateChoice';
import { chosenYear, referenceDay, type ReferenceChoice } from './referenceDay';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Messages per problem code (contracts/ui.md, Meldungen). */
const PROBLEMS: Readonly<Record<string, string>> = {
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  NO_CREDITOR:
    'Die Gläubigerdaten fehlen noch. Ein Administrator trägt sie unter „Verwaltung“, „Beitragseinzug“ ein.',
  CREDITOR_NOT_CHECKED:
    'Die Gläubigerdaten wurden geändert. Eine andere Person als die ändernde muss sie zuerst prüfen.',
  NO_PREMIUM_RATE:
    'Für dieses Wirtschaftsjahr ist kein Prämiensatz hinterlegt. Ein Administrator trägt ihn unter „Verwaltung“, „Beitragseinzug“ ein.',
  NO_REDUCTION_CUTOFF:
    'Für dieses Wirtschaftsjahr ist kein Stichtag für Reduzierungen hinterlegt. Ein Administrator trägt ihn unter „Verwaltung“, „Beitragseinzug“ ein.',
  PREVIEW_OUTDATED:
    'Seit der Vorschau haben sich Mandate oder Einstellungen geändert. Bitte die Vorschau erneut anzeigen und prüfen.',
  FORMAT_VERSION_NOT_ALLOWED: 'Diese Version ist für das Wirtschaftsjahr nicht mehr gültig.',
  DUE_DATE_NOT_ALLOWED:
    'Der Fälligkeitstag muss frühestens der zweite Bankgeschäftstag ab heute und höchstens 30 Tage entfernt sein.',
  REPEAT_NOT_CONFIRMED:
    'Für dieses oder ein überschneidendes Wirtschaftsjahr gibt es schon eine Datei. Bitte die Vorschau erneut anzeigen und dort bestätigen, dass Sie eine weitere erzeugen wollen.',
  NO_DEBITS: 'Kein Mandat hat eine Einzugsermächtigung. Es gibt nichts einzuziehen.',
  STALE_VERSION:
    'Die Gläubigerdaten wurden inzwischen erneut geändert. Die Seite wurde neu geladen.',
  RESTORE_IN_PROGRESS: 'Der Beitragseinzug ist wegen Wartungsarbeiten vorübergehend nicht möglich.',
  VALIDATION_FAILED: 'Bitte Stand, Version und Fälligkeitstag prüfen.',
};

/** Reasons why a mandate is on the list for invoicing. */
const REASONS: Readonly<Record<ContributionListEntry['reason'], string>> = {
  NO_DIRECT_DEBIT: 'Barzahler (keine Einzugsermächtigung)',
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
  const dueId = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [overview, setOverview] = useState<ContributionOverview | undefined>(undefined);
  const [reference, setReference] = useState<ReferenceChoice>({ kind: 'today' });
  const [dayRefused, setDayRefused] = useState(false);
  const [version, setVersion] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [preview, setPreview] = useState<ContributionPreview | undefined>(undefined);
  const [confirmRepeat, setConfirmRepeat] = useState(false);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const [reloads, setReloads] = useState(0);
  /** Counts the choices; the answer to an earlier choice must not appear (027 FR-019). */
  const choices = useRef(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const year = overview === undefined ? undefined : chosenYear(reference, overview);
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
        setVersion((current) => current || (running?.formatVersions[0] ?? ''));
        setDueDate((current) => current || loaded.earliestDueDate);
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(contributionProblemText(error)));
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
    if (error instanceof ApiProblem && error.code === 'PREVIEW_OUTDATED') {
      setPreview(undefined);
      setConfirmRepeat(false);
    }
    if (
      error instanceof ApiProblem &&
      error.fieldErrors.some((rejected) => rejected.field === 'referenceDate')
    ) {
      setDayRefused(true);
      // The limits moved, for example with a new fiscal year while the page was open.
      setReloads((count) => count + 1);
    }
    setMessage(refused(contributionProblemText(error)));
  }

  /** Discards the preview, also one still on its way, and the confirmation that belongs to it. */
  function discardPreview(): void {
    choices.current += 1;
    setPreview(undefined);
    setConfirmRepeat(false);
  }

  /**
   * Chooses another reference day; the newest version of its fiscal year is preselected.
   *
   * @param next the choice
   */
  function chooseReference(next: ReferenceChoice): void {
    setReference(next);
    setDayRefused(false);
    setVersion(overview === undefined ? '' : (chosenYear(next, overview)?.formatVersions[0] ?? ''));
    discardPreview();
  }

  /**
   * Loads the preview.
   *
   * @param event the submit event
   */
  async function showPreview(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (overview === undefined) {
      return;
    }
    const choice = choices.current;
    setBusy(true);
    setMessage(undefined);
    try {
      const loaded = await previewContribution({
        referenceDate: referenceDay(reference, overview),
        formatVersion: version,
        dueDate,
        confirmRepeat: false,
      });
      if (choice === choices.current) {
        setPreview(loaded);
        setConfirmRepeat(false);
      }
    } catch (error: unknown) {
      if (choice === choices.current) {
        setPreview(undefined);
        failed(error);
      }
    } finally {
      setBusy(false);
    }
  }

  /**
   * Creates and saves the file of a preview; its numbers go along, so the server refuses the file if
   * something changed since (027 FR-021).
   *
   * @param shown the preview shown
   */
  async function create(shown: ContributionPreview): Promise<void> {
    setBusy(true);
    setMessage(undefined);
    try {
      const file = await createContributionFile(shown, confirmRepeat);
      save(file.blob, file.fileName ?? 'beitragseinzug.xml');
      setMessage(
        succeeded(
          'Die Datei wurde erzeugt und heruntergeladen. Bitte reichen Sie sie über das Online-Banking ein. VERA speichert die Datei nicht.',
        ),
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
      setMessage(succeeded('Danke. Die Prüfung der Gläubigerdaten ist bestätigt.'));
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
        laufenden Mandaten mit Einzugsermächtigung. Der Beitrag richtet sich nach der Gesamtsumme am
        gewählten Tag. Reduzierungen nach dem Stichtag senken ihn nicht. Die Summe wird auf volle
        1.000 € aufgerundet und mit dem Prämiensatz des Wirtschaftsjahres multipliziert. Mandate
        ohne Einzugsermächtigung stehen mit ihrem Beitrag auf einer Liste für die Rechnung.
      </p>
      <ResultMessage result={message} />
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
          <ReferenceDateChoice
            overview={overview}
            choice={reference}
            refused={dayRefused}
            onChange={chooseReference}
          />
          <fieldset>
            <legend>Version der Datei</legend>
            {year?.formatVersions.length === 0 && (
              <p className="warning">Für dieses Wirtschaftsjahr ist heute keine Version gültig.</p>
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
                    discardPreview();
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
          <p className="field">
            <label htmlFor={dueId}>Fälligkeitstag</label>{' '}
            <input
              id={dueId}
              type="date"
              required
              min={overview.earliestDueDate}
              max={overview.latestDueDate}
              value={dueDate}
              onChange={(event) => {
                setDueDate(event.target.value);
                discardPreview();
              }}
            />
          </p>
          <p className="hint">
            Frühestens {formatDate(overview.earliestDueDate)} (zweiter Bankgeschäftstag ab heute),
            spätestens {formatDate(overview.latestDueDate)}. Die Bank zieht am Fälligkeitstag ein.
          </p>
          <button
            type="submit"
            className="primary"
            disabled={blocked || busy || version === '' || dueDate === ''}
          >
            Vorschau anzeigen
          </button>
        </form>
      )}
      {preview !== undefined && (
        <PreviewBox
          preview={preview}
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
            className="primary"
            disabled={!renewed || busy || (preview.previousRuns.length > 0 && !confirmRepeat)}
            onClick={() => void create(preview)}
          >
            Datei für {preview.fiscalYear.label} erzeugen und herunterladen
          </button>
        </>
      )}
      {year !== undefined && year.runs.length > 0 && <Runs year={year} />}
    </section>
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
      <dl className="entries">
        <div className="entry">
          <dt>bisher</dt>
          <dd>{notice.before === null ? 'keine' : creditorText(notice.before)}</dd>
        </div>
        <div className="entry">
          <dt>neu</dt>
          <dd>{notice.after === null ? 'keine' : creditorText(notice.after)}</dd>
        </div>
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
 * @param props.confirmRepeat whether a repeat is confirmed
 * @param props.onConfirmRepeat called when the confirmation changes
 * @returns the preview
 */
function PreviewBox({
  preview,
  confirmRepeat,
  onConfirmRepeat,
}: {
  readonly preview: ContributionPreview;
  readonly confirmRepeat: boolean;
  readonly onConfirmRepeat: (confirmed: boolean) => void;
}): React.JSX.Element {
  // Only the sheet of the chosen list is in the document: print.css prints every sheet it finds.
  const [sheet, setSheet] = useState<'raised' | 'list' | undefined>(undefined);

  /**
   * Prints one of the lists.
   *
   * @param chosen the list
   */
  function print(chosen: 'raised' | 'list'): void {
    flushSync(() => {
      setSheet(chosen);
    });
    window.print();
  }

  return (
    <section aria-label="Vorschau" className="box">
      <h2>
        Vorschau Wirtschaftsjahr {preview.fiscalYear.label}, Stand{' '}
        {formatDate(preview.referenceDate)}
      </h2>
      <dl className="entries">
        <div className="entry">
          <dt>Lastschriften</dt>
          <dd>
            {preview.debitCount} Mandate, zusammen {formatAmount(preview.debitSum)} €
          </dd>
        </div>
        <div className="entry">
          <dt>Liste für die Rechnung</dt>
          <dd>
            {preview.listCount} Mandate, zusammen {formatAmount(preview.listSum)} €
          </dd>
        </div>
        {preview.archivedCount > 0 && (
          <div className="entry">
            <dt>davon inzwischen archiviert</dt>
            <dd>{preview.archivedCount} Mandate</dd>
          </div>
        )}
        <div className="entry">
          <dt>Prämiensatz</dt>
          <dd>{formatPerMille(preview.premiumRate.perMille)}</dd>
        </div>
        <div className="entry">
          <dt>Stichtag für Reduzierungen</dt>
          <dd>{formatDate(preview.reductionCutoff)}</dd>
        </div>
        <div className="entry">
          <dt>Version und Fälligkeit</dt>
          <dd>
            {preview.formatVersion}, fällig am {formatDate(preview.dueDate)}
          </dd>
        </div>
      </dl>
      {preview.changedNames > 0 && (
        <p className="hint">
          {preview.changedNames} Namen von Kontoinhabern enthalten Zeichen, die SEPA nicht erlaubt.
          Sie werden in der Datei umgeschrieben, zum Beispiel ä zu ae.
        </p>
      )}
      {preview.previousRuns.length > 0 && (
        <div className="warning">
          <p>
            Achtung: Für das Wirtschaftsjahr {preview.fiscalYear.label} oder ein Wirtschaftsjahr,
            das sich damit überschneidet, wurde bereits eine Datei erzeugt. Wird auch die neue Datei
            eingereicht, können Beiträge doppelt eingezogen werden.
          </p>
          <ul>
            {preview.previousRuns.map((run) => (
              <li key={run.sha256 + run.createdAt}>
                am {formatDateTime(run.createdAt)} von {run.createdBy}, Stand{' '}
                {run.referenceDate === null
                  ? 'am Tag der Erzeugung'
                  : formatDate(run.referenceDate)}
                , Version {run.formatVersion}, fällig am {formatDate(run.dueDate)} ({run.debitCount}{' '}
                Lastschriften, {formatAmount(run.debitSum)} €)
              </li>
            ))}
          </ul>
          <label>
            <input
              type="checkbox"
              checked={confirmRepeat}
              onChange={(event) => {
                onConfirmRepeat(event.target.checked);
              }}
            />{' '}
            Ich will trotzdem eine weitere Datei erzeugen, zum Beispiel weil die erste nicht
            eingereicht wurde.
          </label>
        </div>
      )}
      <h3>Mandate mit höherer beitragsrelevanter Summe</h3>
      <RaisedList preview={preview} />
      {preview.raised.length > 0 && (
        <button
          type="button"
          onClick={() => {
            print('raised');
          }}
        >
          Liste drucken / als PDF sichern
        </button>
      )}
      {sheet === 'raised' &&
        preview.raised.length > 0 &&
        createPortal(<RaisedSheet preview={preview} />, document.body)}
      <h3>Mandate ohne Lastschrift</h3>
      {preview.list.length === 0 ? (
        <p>Keine. Alle laufenden Mandate werden eingezogen.</p>
      ) : (
        <>
          <TableScroll label="Tabelle der Mandate ohne Lastschrift">
            <ListTable list={preview.list} />
          </TableScroll>
          <button
            type="button"
            onClick={() => {
              print('list');
            }}
          >
            Liste drucken / als PDF sichern
          </button>
          {sheet === 'list' && createPortal(<ListSheet preview={preview} />, document.body)}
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
          <th scope="col" className="amount">
            Gesamtsumme
          </th>
          <th scope="col" className="amount">
            Beitrag
          </th>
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
            <td className="amount">
              {formatAmount(entry.totalInsuredSum)} €
              {entry.contributionBasis !== entry.totalInsuredSum && (
                <div>beitragsrelevant: {formatAmount(entry.contributionBasis)} €</div>
              )}
            </td>
            <td className="amount">{formatAmount(entry.contribution)} €</td>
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
      <PrintMark />
      <p>
        Prämiensatz {formatPerMille(preview.premiumRate.perMille)} der auf volle 1.000 €
        aufgerundeten Gesamtsumme am {formatDate(preview.referenceDate)}. Reduzierungen nach dem{' '}
        {formatDate(preview.reductionCutoff)} senken den Beitrag nicht; dann zählt die
        beitragsrelevante Summe. {preview.listCount} Mandate, zusammen{' '}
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
      <TableScroll label={`Tabelle der Dateien ${year.label}`}>
        <table>
          <thead>
            <tr>
              <th scope="col">erzeugt am</th>
              <th scope="col">Stand vom</th>
              <th scope="col">von</th>
              <th scope="col">Version</th>
              <th scope="col">fällig am</th>
              <th scope="col" className="amount">
                Lastschriften
              </th>
              <th scope="col" className="amount">
                Summe
              </th>
              <th scope="col">Prüfwert</th>
            </tr>
          </thead>
          <tbody>
            {year.runs.map((run: ContributionRun) => (
              <tr key={run.sha256 + run.createdAt}>
                <td>{formatDateTime(run.createdAt)}</td>
                <td>
                  {run.referenceDate === null ? 'Tag der Erzeugung' : formatDate(run.referenceDate)}
                </td>
                <td>{run.createdBy}</td>
                <td>{run.formatVersion}</td>
                <td>{formatDate(run.dueDate)}</td>
                <td className="amount">{run.debitCount}</td>
                <td className="amount">{formatAmount(run.debitSum)} €</td>
                <td>
                  <span title={run.sha256}>{run.sha256.slice(0, 12)} …</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </TableScroll>
    </>
  );
}
