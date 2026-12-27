/**
 * Page `/mandate/uebernahme`: takeover of mandates from the old system VERA (024 contracts/ui.md).
 *
 * Step 1 chooses a package (`.zip`) or a single file (`.vera`), step 2 shows the preview per file
 * with hints, errors and a decision, step 3 the result per file. The file stays in the browser and
 * is sent again for the import; the server keeps nothing in between.
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { DETAILS_MISSING } from '../settings/TrustedPersonContext';
import {
  getLegacyImportStatus,
  importLegacyFiles,
  previewLegacyImport,
  type LegacyDecision,
  type LegacyImportResult,
  type LegacyMessage,
  type LegacyPreview,
  type LegacyPreviewEntry,
} from './legacyImportApi';
import { TableScroll } from '../../shared/ui/TableScroll';
import './mandatePages.css';

/** Shown while the import is switched off. */
export const NOT_AVAILABLE = 'Die Übernahme aus dem Altsystem ist derzeit nicht verfügbar.';

/** Messages of refusals of the whole request. */
const PROBLEMS: Readonly<Record<string, string>> = {
  IMPORT_DISABLED: NOT_AVAILABLE,
  SETTINGS_INCOMPLETE:
    'Mandate können erst übernommen werden, wenn ein Administrator den Briefkopf des Versicherungsscheins unter „Organisation“ vollständig gepflegt hat.',
  TRUSTED_PERSON_INCOMPLETE: DETAILS_MISSING,
  USAGE_LIMIT_EXCEEDED:
    'In dieser Stunde wurden bereits 30 Vorschauen oder Übernahmen gestartet. Bitte später erneut versuchen.',
  PAYLOAD_TOO_LARGE: 'Die Datei ist größer als 25 MB.',
  VALIDATION_FAILED: 'Die Auswahl passt nicht zur Datei. Bitte die Vorschau erneut anzeigen.',
};

/** Reasons why a package is rejected as a whole (024 FR-012). */
const PACKAGE_REASONS: Readonly<Record<string, string>> = {
  TOO_MANY_ENTRIES: 'Das Paket enthält mehr als 500 Einträge.',
  TOO_LARGE_UNPACKED: 'Das Paket ist entpackt größer als 200 MB.',
  SUSPICIOUS_RATIO: 'Das Paket lässt sich auffällig stark entpacken und wird nicht gelesen.',
  NOT_A_ZIP: 'Die Datei ist kein lesbares ZIP-Paket.',
  NO_VERA_FILES: 'Das Paket enthält keine Datei des Altsystems (*.vera).',
};

/** Hints and errors of a file (024 data-model.md: LegacyPreviewEntry.notes, .errors). */
const MESSAGES: Readonly<Record<string, string>> = {
  OPTIONAL_OMITTED: 'Ungültige Angabe weggelassen',
  POSITION_DETAIL_OMITTED: 'Angabe einer Position weggelassen',
  GROUP_NAME_OMITTED: 'Name eines Stalls oder Raums ersetzt',
  UNKNOWN_ARTICLE: 'Artikel nicht zuzuordnen, als allgemeine Position übernommen – bitte prüfen',
  SINGLE_ITEM_REVIEW: 'Einzelstück: Abschreibung ab 1.1. des Folgejahres – bitte prüfen',
  HARVEST_NOT_CALCULATED: 'Erntewert nur als Betrag übernommen – bitte prüfen',
  HARVEST_AMOUNT_DIFFERS: 'Erntewert neu berechnet',
  TOTAL_DIFFERS: 'Gesamtsumme weicht vom letzten Ausdruck ab',
  ROWS_WITHOUT_ARTICLE: 'Zeilen ohne Artikel nicht übernommen',
  ZERO_ROWS_IGNORED: 'Zeilen ohne Betrag nicht übernommen',
  FIRST_NAME_ONLY: 'Der Nachname fehlt; der Vorname wurde als Nachname übernommen.',
  FILE_UNREADABLE: 'Keine gültige VERA-Datei oder nicht lesbar',
  NOT_ONE_MANDATE: 'Die Datei enthält nicht genau ein Mandat',
  INVALID_FIELDS: 'Ungültige Pflichtangabe',
  UNKNOWN_SUM: 'Artikel ohne erkennbare Summe',
  NOTES_TOO_LONG: 'Notizen länger als 2.000 Zeichen',
  TOO_LARGE: 'Datei zu groß',
  TOO_MANY_POSITIONS: 'Mehr Positionen, als die Prüfgrenzen erlauben',
  CONTENT_TOO_LARGE: 'Das Mandat ist zu groß zum Speichern',
  TOO_MANY_GROUPS: 'Mehr als 50 Gruppen',
  NUMBER_TWICE_IN_PACKAGE: 'Mandatsnummer zweimal im Paket',
  NUMBER_TAKEN: 'Mandatsnummer bereits vergeben',
  NOT_REPLACEABLE: 'Das Mandat lässt sich nicht mehr ersetzen',
  DUPLICATE_OWN_OPEN: 'Mandat mit dieser Nummer vorhanden',
  DUPLICATE_OWN_CLOSED: 'Mandat mit dieser Nummer bereits abgeschlossen',
};

/** Texts of the status of a file. */
const STATUS: Readonly<Record<LegacyPreviewEntry['status'], string>> = {
  IMPORTABLE: 'übernehmbar',
  DUPLICATE_OWN_OPEN: 'eigenes Mandat vorhanden, noch nicht abgeschlossen',
  DUPLICATE_OWN_CLOSED: 'eigenes Mandat vorhanden und abgeschlossen',
  NUMBER_TAKEN: 'Mandatsnummer bereits vergeben',
  REJECTED: 'nicht übernehmbar',
};

/** Texts of the outcome of a file. */
const OUTCOMES: Readonly<Record<LegacyImportResult['outcome'], string>> = {
  IMPORTED: 'übernommen',
  REPLACED: 'ersetzt',
  SKIPPED: 'übersprungen',
  REJECTED: 'nicht übernommen',
};

/** What happens with a file. */
type Action = LegacyDecision['action'];

/** The choice of the trusted person for one file. */
interface Choice {
  readonly action: Action;
  readonly validFrom: string;
  /** For a file without valid number: an assigned number or a new one. */
  readonly numberChoice: 'assigned' | 'new' | undefined;
  readonly assignedNumber: string;
}

/**
 * The actions that a file allows.
 *
 * @param entry the file
 * @returns the allowed actions
 */
export function allowedActions(entry: LegacyPreviewEntry): readonly Action[] {
  switch (entry.status) {
    case 'IMPORTABLE':
      return ['IMPORT', 'SKIP'];
    case 'DUPLICATE_OWN_OPEN':
      return ['REPLACE', 'SKIP'];
    default:
      return ['SKIP'];
  }
}

/** Texts of the actions. */
const ACTIONS: Readonly<Record<Action, string>> = {
  IMPORT: 'übernehmen',
  REPLACE: 'ersetzen',
  SKIP: 'überspringen',
};

/**
 * The first choice of a file: take over what can be taken over, never replace by default.
 *
 * @param entry the file
 * @param before the choice before a refreshed preview, if any
 * @returns the choice
 */
function initialChoice(entry: LegacyPreviewEntry, before: Choice | undefined): Choice {
  const allowed = allowedActions(entry);
  const kept = before !== undefined && allowed.includes(before.action) ? before.action : undefined;
  return {
    action: kept ?? (entry.status === 'IMPORTABLE' ? 'IMPORT' : 'SKIP'),
    validFrom: before?.validFrom ?? '',
    numberChoice: before?.numberChoice,
    assignedNumber: before?.assignedNumber ?? '',
  };
}

/**
 * A hint or error as text.
 *
 * @param message the message
 * @returns the text with its detail
 */
function messageText(message: LegacyMessage): string {
  const text = MESSAGES[message.code] ?? message.code;
  return message.detail === undefined ? text : `${text}: ${message.detail}`;
}

/**
 * Why the choices cannot be sent yet, per file.
 *
 * @param entries the files of the preview
 * @param choices the choices by file
 * @returns the problem per file ID; empty if all choices are complete
 */
export function choiceProblems(
  entries: readonly LegacyPreviewEntry[],
  choices: Readonly<Record<string, Choice>>,
): Record<string, string> {
  const problems: Record<string, string> = {};
  for (const entry of entries) {
    const choice = choices[entry.entryId];
    if (choice === undefined || choice.action === 'SKIP') {
      continue;
    }
    if (entry.needsValidFrom && choice.validFrom === '') {
      problems[entry.entryId] = 'Bitte „gültig ab“ eingeben.';
    } else if (entry.needsMandateNumber && choice.numberChoice === undefined) {
      problems[entry.entryId] = 'Bitte angeben, ob es eine zugewiesene Mandatsnummer gibt.';
    } else if (entry.needsMandateNumber && choice.numberChoice === 'assigned') {
      const number = Number.parseInt(choice.assignedNumber, 10);
      if (!/^\d{5}$/.test(choice.assignedNumber) || number < 10000) {
        problems[entry.entryId] = 'Bitte eine fünfstellige Mandatsnummer ab 10000 eingeben.';
      } else if (entry.mandateNumber !== number) {
        problems[entry.entryId] = 'Bitte mit „Vorschau aktualisieren“ die Nummer prüfen lassen.';
      }
    }
  }
  return problems;
}

/**
 * The decisions to send.
 *
 * @param entries the files of the preview
 * @param choices the choices by file
 * @returns one decision per file
 */
export function decisionsOf(
  entries: readonly LegacyPreviewEntry[],
  choices: Readonly<Record<string, Choice>>,
): LegacyDecision[] {
  return entries.map((entry) => {
    const choice = choices[entry.entryId];
    if (choice === undefined || choice.action === 'SKIP') {
      return { entryId: entry.entryId, action: 'SKIP' };
    }
    const decision: LegacyDecision = { entryId: entry.entryId, action: choice.action };
    if (entry.needsValidFrom) {
      decision.validFrom = choice.validFrom;
    }
    if (entry.needsMandateNumber) {
      if (choice.numberChoice === 'new') {
        decision.newNumber = true;
      } else {
        decision.mandateNumber = Number.parseInt(choice.assignedNumber, 10);
      }
    }
    return decision;
  });
}

/**
 * The text of a refusal of the whole request.
 *
 * @param error the error
 * @returns the text
 */
function problemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    if (error.code === 'PACKAGE_REJECTED') {
      return `Das Paket wurde nicht gelesen. ${PACKAGE_REASONS[error.reason ?? ''] ?? ''}`.trim();
    }
    if (error.status === 413) {
      return PROBLEMS.PAYLOAD_TOO_LARGE ?? '';
    }
    return PROBLEMS[error.code] ?? 'Die Anfrage ist fehlgeschlagen. Bitte später erneut versuchen.';
  }
  return 'Die Anfrage ist fehlgeschlagen. Bitte später erneut versuchen.';
}

/**
 * The page.
 *
 * @returns the page
 */
export function LegacyImportPage(): React.JSX.Element {
  const [enabled, setEnabled] = useState<boolean | undefined>(undefined);
  const [file, setFile] = useState<File | undefined>(undefined);
  const [preview, setPreview] = useState<LegacyPreview | undefined>(undefined);
  const [choices, setChoices] = useState<Record<string, Choice>>({});
  const [results, setResults] = useState<readonly LegacyImportResult[] | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const [showProblems, setShowProblems] = useState(false);

  useEffect(() => {
    let active = true;
    getLegacyImportStatus().then(
      (status) => {
        if (active) {
          setEnabled(status.enabled);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setEnabled(false);
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Loads the preview, with the numbers entered so far.
   *
   * @param chosen the file
   * @param before the choices before
   */
  async function loadPreview(chosen: File, before: Record<string, Choice>): Promise<void> {
    setBusy(true);
    setFailure(undefined);
    try {
      const assignments = Object.entries(before)
        .filter(
          ([, choice]) =>
            choice.numberChoice === 'assigned' && /^\d{5}$/.test(choice.assignedNumber),
        )
        .map(([entryId, choice]) => ({
          entryId,
          mandateNumber: Number.parseInt(choice.assignedNumber, 10),
        }));
      const loaded = await previewLegacyImport(chosen, assignments);
      const next: Record<string, Choice> = {};
      for (const entry of loaded.entries) {
        next[entry.entryId] = initialChoice(entry, before[entry.entryId]);
      }
      setPreview(loaded);
      setChoices(next);
      setShowProblems(false);
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      setFailure(problemText(error));
      if (error instanceof ApiProblem && error.code === 'IMPORT_DISABLED') {
        setEnabled(false);
      }
    } finally {
      setBusy(false);
    }
  }

  /** Takes over the chosen files. */
  async function takeOver(): Promise<void> {
    if (file === undefined || preview === undefined) {
      return;
    }
    if (Object.keys(choiceProblems(preview.entries, choices)).length > 0) {
      setShowProblems(true);
      return;
    }
    setBusy(true);
    setFailure(undefined);
    try {
      setResults(await importLegacyFiles(file, decisionsOf(preview.entries, choices)));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        setFailure(problemText(error));
      }
    } finally {
      setBusy(false);
    }
  }

  /**
   * Changes the choice of one file.
   *
   * @param entryId the file
   * @param change the changed parts
   */
  function choose(entryId: string, change: Partial<Choice>): void {
    setChoices((current) => {
      const before = current[entryId];
      return before === undefined ? current : { ...current, [entryId]: { ...before, ...change } };
    });
  }

  if (enabled === undefined) {
    return (
      <section>
        <h1>Übernahme aus dem Altsystem</h1>
        <p aria-busy="true">Wird geladen …</p>
      </section>
    );
  }
  if (!enabled) {
    return (
      <section>
        <h1>Übernahme aus dem Altsystem</h1>
        <p role="status" className="notice">
          {NOT_AVAILABLE}
        </p>
        <p>
          <Link to="/mandate">Zurück zu „Meine Mandate“</Link>
        </p>
      </section>
    );
  }

  if (results !== undefined && preview !== undefined) {
    const names = new Map(preview.entries.map((entry) => [entry.entryId, entry.entryName]));
    const done = results.filter((r) => r.outcome === 'IMPORTED' || r.outcome === 'REPLACED');
    return (
      <section>
        <h1>Übernahme aus dem Altsystem</h1>
        <p role="status" className={done.length > 0 ? 'success' : 'notice'}>
          {done.length === 1
            ? '1 Mandat wurde übernommen.'
            : `${String(done.length)} Mandate wurden übernommen.`}{' '}
          Bitte prüfen Sie jedes Mandat und schließen Sie Version 1 ab.
        </p>
        <TableScroll label="Tabelle der Ergebnisse">
          <table>
            <caption>Ergebnis je Datei</caption>
            <thead>
              <tr>
                <th scope="col">Datei</th>
                <th scope="col">Ergebnis</th>
                <th scope="col">Mandat</th>
              </tr>
            </thead>
            <tbody>
              {results.map((result) => (
                <tr key={result.entryId}>
                  <td>{names.get(result.entryId)}</td>
                  <td>
                    {OUTCOMES[result.outcome]}
                    {result.errors.length > 0 && (
                      <ul>
                        {result.errors.map((error) => (
                          <li key={`${error.code}-${error.detail ?? ''}`}>{messageText(error)}</li>
                        ))}
                      </ul>
                    )}
                  </td>
                  <td>
                    {result.mandateId !== undefined && (
                      <Link to={`/mandate/${result.mandateId}`}>Mandat öffnen</Link>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
        <p>
          <Link to="/mandate">Zu „Meine Mandate“</Link>
        </p>
      </section>
    );
  }

  const problems = preview === undefined ? {} : choiceProblems(preview.entries, choices);

  return (
    <section>
      <h1>Übernahme aus dem Altsystem</h1>
      <p>
        Wählen Sie das ZIP-Paket der Sicherung des Altsystems oder eine einzelne Datei (*.vera). Die
        Vorschau speichert nichts; übernommen wird erst nach Ihrer Bestätigung.
      </p>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          if (file !== undefined) {
            void loadPreview(file, {});
          }
        }}
      >
        <div className="field">
          <label htmlFor="legacy-file">Datei (.zip oder .vera)</label>
          <input
            id="legacy-file"
            type="file"
            accept=".zip,.vera"
            onChange={(event) => {
              setFile(event.target.files?.[0]);
              setPreview(undefined);
              setResults(undefined);
            }}
          />
        </div>
        <div className="actions">
          <button
            type="submit"
            // After the preview the next step is to take over the files.
            {...(preview === undefined ? { className: 'primary' } : {})}
            disabled={file === undefined || busy}
          >
            Vorschau anzeigen
          </button>
        </div>
      </form>
      {failure !== undefined && <p role="alert">{failure}</p>}
      {busy && <p aria-busy="true">Bitte warten …</p>}
      {preview !== undefined && (
        <>
          <p role="status">
            {preview.entries.length === 1
              ? '1 Datei gelesen.'
              : `${String(preview.entries.length)} Dateien gelesen.`}
            {preview.skipped.length > 0 &&
              ` Übersprungen, da keine Datei des Altsystems: ${preview.skipped.join(', ')}.`}
          </p>
          <TableScroll label="Tabelle der Vorschau" className="import-preview">
            <table>
              <caption>Vorschau je Datei</caption>
              <thead>
                <tr>
                  <th scope="col">Datei</th>
                  <th scope="col">Mandatsnummer</th>
                  <th scope="col">Name</th>
                  <th scope="col" className="amount">
                    Gesamtsumme
                  </th>
                  <th scope="col" className="amount">
                    Letzter Ausdruck
                  </th>
                  <th scope="col" className="amount">
                    Positionen
                  </th>
                  <th scope="col">Hinweise</th>
                  <th scope="col">Auswahl</th>
                </tr>
              </thead>
              <tbody>
                {preview.entries.map((entry) => (
                  <PreviewRow
                    key={entry.entryId}
                    entry={entry}
                    choice={choices[entry.entryId]}
                    problem={showProblems ? problems[entry.entryId] : undefined}
                    onChoose={(change) => {
                      choose(entry.entryId, change);
                    }}
                  />
                ))}
              </tbody>
            </table>
          </TableScroll>
          <div className="actions">
            {preview.entries.some((entry) => entry.needsMandateNumber) && (
              <button
                type="button"
                disabled={busy || file === undefined}
                onClick={() => {
                  if (file !== undefined) {
                    void loadPreview(file, choices);
                  }
                }}
              >
                Vorschau aktualisieren
              </button>
            )}
            <button
              type="button"
              className="primary"
              disabled={busy}
              onClick={() => {
                void takeOver();
              }}
            >
              Ausgewählte übernehmen
            </button>
          </div>
        </>
      )}
    </section>
  );
}

/** Properties of a row of the preview. */
interface PreviewRowProps {
  readonly entry: LegacyPreviewEntry;
  readonly choice: Choice | undefined;
  readonly problem: string | undefined;
  readonly onChoose: (change: Partial<Choice>) => void;
}

/**
 * One file of the preview with its decision.
 *
 * @param props the properties
 * @param props.entry the file
 * @param props.choice the choice of the trusted person
 * @param props.problem why the choice is not complete yet, if shown
 * @param props.onChoose changes the choice
 * @returns the row
 */
function PreviewRow({ entry, choice, problem, onChoose }: PreviewRowProps): React.JSX.Element {
  const id = `legacy-${entry.entryId.slice(0, 12)}`;
  const differs =
    entry.lastPrintTotal !== null &&
    entry.lastPrintTotal !== undefined &&
    entry.totalSumNew !== null &&
    entry.totalSumNew !== undefined &&
    entry.lastPrintTotal !== entry.totalSumNew;
  const allowed = allowedActions(entry);
  const messages = [...entry.errors, ...entry.notes];
  return (
    <tr>
      <th scope="row">{entry.entryName}</th>
      <td>{entry.mandateNumber ?? (entry.needsMandateNumber ? 'ohne gültige Nummer' : '–')}</td>
      <td>{entry.policyholderName ?? '–'}</td>
      <td className={differs ? 'amount difference' : 'amount'}>
        {entry.totalSumNew === null || entry.totalSumNew === undefined
          ? '–'
          : `${formatAmount(entry.totalSumNew)} €`}
      </td>
      <td className={differs ? 'amount difference' : 'amount'}>
        {entry.lastPrintTotal === null || entry.lastPrintTotal === undefined
          ? 'kein Ausdruck'
          : `${formatAmount(entry.lastPrintTotal)} €`}
        {entry.validFrom !== null && entry.validFrom !== undefined && (
          <> (gültig ab {formatDate(entry.validFrom)})</>
        )}
      </td>
      <td className="amount">{entry.positionCount}</td>
      <td id={`${id}-hints`}>
        <span>{STATUS[entry.status]}</span>
        {messages.length > 0 && (
          <ul>
            {messages.map((message, index) => (
              <li key={`${message.code}-${String(index)}`}>{messageText(message)}</li>
            ))}
          </ul>
        )}
      </td>
      <td>
        {choice !== undefined && (
          <fieldset
            aria-describedby={`${id}-hints${problem === undefined ? '' : ` ${id}-problem`}`}
          >
            <legend>Auswahl für {entry.entryName}</legend>
            {allowed.map((action) => (
              <label key={action}>
                <input
                  type="radio"
                  name={`${id}-action`}
                  checked={choice.action === action}
                  onChange={() => {
                    onChoose({ action });
                  }}
                />
                {ACTIONS[action]}
              </label>
            ))}
            {entry.needsValidFrom && choice.action !== 'SKIP' && (
              <label>
                gültig ab (Pflicht)
                <input
                  type="date"
                  required
                  value={choice.validFrom}
                  onChange={(event) => {
                    onChoose({ validFrom: event.target.value });
                  }}
                />
              </label>
            )}
            {entry.needsMandateNumber && choice.action !== 'SKIP' && (
              <fieldset>
                <legend>Gibt es inzwischen eine zugewiesene Mandatsnummer?</legend>
                <label>
                  <input
                    type="radio"
                    name={`${id}-number`}
                    checked={choice.numberChoice === 'assigned'}
                    onChange={() => {
                      onChoose({ numberChoice: 'assigned' });
                    }}
                  />
                  Ja, Mandatsnummer:
                </label>
                <input
                  type="text"
                  inputMode="numeric"
                  aria-label="Zugewiesene Mandatsnummer"
                  maxLength={5}
                  value={choice.assignedNumber}
                  disabled={choice.numberChoice !== 'assigned'}
                  onChange={(event) => {
                    onChoose({ assignedNumber: event.target.value.trim() });
                  }}
                />
                <label>
                  <input
                    type="radio"
                    name={`${id}-number`}
                    checked={choice.numberChoice === 'new'}
                    onChange={() => {
                      onChoose({ numberChoice: 'new' });
                    }}
                  />
                  Nein, neue Nummer vergeben
                </label>
              </fieldset>
            )}
            {problem !== undefined && (
              <p id={`${id}-problem`} role="alert">
                {problem}
              </p>
            )}
          </fieldset>
        )}
      </td>
    </tr>
  );
}
