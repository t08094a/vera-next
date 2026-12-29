/**
 * Page `/geschaeftsstelle/sonstige-positionen`: positions without template over all running mandates,
 * equal and similar titles together (048 US3, US4, FR-013 to FR-020; contracts/ui.md). The server
 * never names a mandate; titles live only in the state of this page.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';
import { GROUP_SUMS } from '../mandates/positionGroups';
import { areaLabel } from '../mandates/positionTemplates';
import { sumLabel } from '../mandates/sumGroups';
import { normalize, words } from '../search/searchText';
import { AssignmentDialog } from './AssignmentDialog';
import {
  evaluateOtherPositions,
  MAX_ASSIGNED_ROWS,
  otherPositionsProblemText,
  positionsText,
  removeAssignments,
  type OtherPositions,
  type OtherPositionsRow,
} from './otherPositionsApi';

/** Rows shown at once. */
const PAGE_SIZE = 100;

/** Most characters of the term, as for titles. */
const MAX_TERM = 200;

/** One request for an evaluation; a new object for each attempt. */
interface EvaluationRequest {
  readonly assigned: boolean;
}

/** The answer to a request. */
interface Answer {
  readonly request: EvaluationRequest;
  readonly evaluation?: OtherPositions;
  readonly failure?: string;
}

/** What the rows are narrowed to; works in the browser only. */
interface RowFilter {
  readonly text: string;
  readonly sum: string;
}

/** The filter that shows everything. */
const NO_FILTER: RowFilter = { text: '', sum: '' };

/**
 * Evaluates and drops answers to earlier requests.
 *
 * @param request the request
 * @returns the newest answer, possibly to an earlier request
 */
function useEvaluation(request: EvaluationRequest): Answer | undefined {
  const [answer, setAnswer] = useState<Answer | undefined>(undefined);
  useEffect(() => {
    let current = true;
    evaluateOtherPositions(request.assigned).then(
      (evaluation) => {
        if (current) {
          setAnswer({ request, evaluation });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setAnswer({ request, failure: otherPositionsProblemText(error) });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [request]);
  return answer;
}

/**
 * Identifies a row within an evaluation.
 *
 * @param row the row
 * @returns the identifier
 */
function rowId(row: OtherPositionsRow): string {
  return [row.insuredSum, row.group ?? '', row.templateId ?? '', row.key].join('/');
}

/**
 * The rows that match the filter, in the order of the server.
 *
 * @param rows the rows
 * @param filter the filter
 * @returns the hits
 */
function matching(
  rows: readonly OtherPositionsRow[],
  filter: RowFilter,
): readonly OtherPositionsRow[] {
  const wanted = words(filter.text);
  return rows.filter((row) => {
    const title = normalize(row.title);
    return (
      (filter.sum === '' || filter.sum === row.insuredSum) &&
      wanted.every((word) => title.includes(word.text))
    );
  });
}

/**
 * The page.
 *
 * @returns the page
 */
export function OtherPositionsPage(): React.JSX.Element {
  const id = useId();
  const heading = useRef<HTMLHeadingElement>(null);
  const [request, setRequest] = useState<EvaluationRequest>({ assigned: false });
  const [filter, setFilter] = useState(NO_FILTER);
  const [chosen, setChosen] = useState<readonly OtherPositionsRow[]>([]);
  const [assigning, setAssigning] = useState(false);
  const [removing, setRemoving] = useState<OtherPositionsRow | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const answer = useEvaluation(request);
  const busy = answer?.request !== request;
  // Free rows never stand below „Zugeordnet“ and the other way round.
  const shown = answer?.request.assigned === request.assigned ? answer.evaluation : undefined;
  const [firstChosen] = chosen;

  /**
   * Shows what an action led to and evaluates again.
   *
   * @param result the result
   */
  function finish(result: Result): void {
    // The dialog must be gone first, because it keeps the focus; the pressed button may disappear
    // with its row.
    flushSync(() => {
      setAssigning(false);
      setRemoving(undefined);
      setSending(false);
      setChosen([]);
      setMessage(result);
      setRequest({ ...request });
    });
    heading.current?.focus();
  }

  /**
   * Removes the assignments of a row.
   *
   * @param row the row
   * @param templateId its template
   */
  async function remove(row: OtherPositionsRow, templateId: string): Promise<void> {
    setSending(true);
    try {
      const count = await removeAssignments(row, templateId);
      finish(succeeded(`Zuordnung aufgehoben: ${positionsText(count)}.`));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        finish(refused(otherPositionsProblemText(error)));
      }
    }
  }

  return (
    <section aria-busy={busy}>
      <h1 ref={heading} tabIndex={-1}>
        Sonstige Positionen
      </h1>
      <p>
        Positionen ohne Vorlage aus allen laufenden Mandaten. Aus welchem Mandat eine Position
        stammt, zeigt VERA hier nicht; jede Auswertung wird protokolliert.{' '}
        <Link to="/geschaeftsstelle/vorschlaege">Zu den Vorschlägen</Link>
      </p>
      <ResultMessage result={message} />
      <div className="field">
        <label htmlFor={`${id}-view`}>Anzeige</label>
        <select
          id={`${id}-view`}
          value={request.assigned ? 'assigned' : 'free'}
          onChange={(event) => {
            setMessage(undefined);
            setChosen([]);
            setRequest({ assigned: event.target.value === 'assigned' });
          }}
        >
          <option value="free">Frei</option>
          <option value="assigned">Zugeordnet</option>
        </select>
      </div>
      <FilterFields filter={filter} onChange={setFilter} />
      {busy && <p role="status">Mandate werden ausgewertet …</p>}
      {!busy && answer.failure !== undefined && (
        <>
          <p role="alert">{answer.failure}</p>
          <button
            type="button"
            onClick={() => {
              setRequest({ ...request });
            }}
          >
            Erneut versuchen
          </button>
        </>
      )}
      {shown !== undefined && (
        <>
          <EvaluationNotes evaluation={shown} />
          {!request.assigned && (
            <Selection
              chosen={chosen}
              onAssign={() => {
                setMessage(undefined);
                setAssigning(true);
              }}
              onClear={() => {
                setChosen([]);
              }}
            />
          )}
          <RowTable
            // Another filter starts at the top again.
            key={`${String(request.assigned)}/${filter.sum}/${filter.text}`}
            rows={matching(shown.rows, filter)}
            assigned={request.assigned}
            chosen={chosen}
            disabled={busy}
            onToggle={(row) => {
              const without = chosen.filter((other) => rowId(other) !== rowId(row));
              setChosen(without.length === chosen.length ? [...chosen, row] : without);
            }}
            onRemove={(row) => {
              setMessage(undefined);
              setRemoving(row);
            }}
          />
        </>
      )}
      {assigning && firstChosen !== undefined && (
        <AssignmentDialog
          first={firstChosen}
          rows={chosen}
          onDone={finish}
          onCancel={() => {
            setAssigning(false);
          }}
        />
      )}
      {removing?.templateId !== undefined && (
        <ConfirmDialog
          title="Zuordnung aufheben"
          subject={`„${removing.title}“, ${areaLabel(removing)}, Vorlage „${removing.templateTitle ?? ''}“`}
          consequences={[
            `${positionsText(removing.count)} ohne Vorlage: Sie stehen danach wieder unter „Frei“.`,
            'Mandate, Beträge und Versicherungsscheine bleiben unverändert.',
          ]}
          confirmLabel="Zuordnung aufheben"
          reversible
          sending={sending}
          onConfirm={() => {
            if (removing.templateId !== undefined) {
              void remove(removing, removing.templateId);
            }
          }}
          onCancel={() => {
            setRemoving(undefined);
          }}
        />
      )}
    </section>
  );
}

/**
 * The fields that narrow the rows.
 *
 * @param props the properties
 * @param props.filter the filter
 * @param props.onChange called with every change
 * @returns the fields
 */
function FilterFields(props: {
  readonly filter: RowFilter;
  readonly onChange: (filter: RowFilter) => void;
}): React.JSX.Element {
  const { filter, onChange } = props;
  const id = useId();
  return (
    <>
      <div className="field">
        <label htmlFor={`${id}-sum`}>Summe</label>
        <select
          id={`${id}-sum`}
          value={filter.sum}
          onChange={(event) => {
            onChange({ ...filter, sum: event.target.value });
          }}
        >
          <option value="">Alle Summen</option>
          {GROUP_SUMS.map((sum) => (
            <option key={sum} value={sum}>
              {sumLabel(sum)}
            </option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor={`${id}-text`}>Titel suchen</label>
        <input
          id={`${id}-text`}
          type="text"
          autoComplete="off"
          spellCheck={false}
          maxLength={MAX_TERM}
          value={filter.text}
          onChange={(event) => {
            onChange({ ...filter, text: event.target.value });
          }}
        />
      </div>
    </>
  );
}

/**
 * What the evaluation covers and what is missing (048 FR-015).
 *
 * @param props the properties
 * @param props.evaluation the evaluation
 * @returns the notes
 */
function EvaluationNotes(props: { readonly evaluation: OtherPositions }): React.JSX.Element {
  const { mandates, unreadable, totalRows, rows } = props.evaluation;
  return (
    <>
      <p>
        {mandates === 1
          ? '1 Mandat ausgewertet.'
          : `${mandates.toLocaleString('de-DE')} Mandate ausgewertet.`}
      </p>
      {unreadable > 0 && (
        <p className="warning">
          {unreadable === 1
            ? '1 Mandat war nicht lesbar und fehlt.'
            : `${unreadable.toLocaleString('de-DE')} Mandate waren nicht lesbar und fehlen.`}
        </p>
      )}
      {totalRows > rows.length && (
        <p className="notice">
          Es gibt {totalRows.toLocaleString('de-DE')} Zeilen. VERA zeigt und durchsucht die ersten{' '}
          {rows.length.toLocaleString('de-DE')}, häufigste zuerst.
        </p>
      )}
    </>
  );
}

/**
 * The number of chosen rows with what to do with them.
 *
 * @param props the properties
 * @param props.chosen the chosen rows
 * @param props.onAssign called to assign them
 * @param props.onClear called to choose none
 * @returns the area
 */
function Selection(props: {
  readonly chosen: readonly OtherPositionsRow[];
  readonly onAssign: () => void;
  readonly onClear: () => void;
}): React.JSX.Element {
  const { chosen, onAssign, onClear } = props;
  const [first] = chosen;
  const tooMany = chosen.length > MAX_ASSIGNED_ROWS;
  return (
    <>
      <p role="status">
        {first === undefined
          ? 'Keine Zeile gewählt.'
          : `${chosen.length === 1 ? '1 Zeile' : `${String(chosen.length)} Zeilen`} unter „${sumLabel(first.insuredSum)}“ gewählt. Zeilen anderer Summen sind solange gesperrt.`}
        {tooMany && ` Bitte höchstens ${String(MAX_ASSIGNED_ROWS)} Zeilen auf einmal zuordnen.`}
      </p>
      <div className="actions">
        <button
          type="button"
          className="primary"
          disabled={first === undefined || tooMany}
          onClick={onAssign}
        >
          Zuordnen
        </button>
        <button type="button" disabled={first === undefined} onClick={onClear}>
          Auswahl aufheben
        </button>
      </div>
    </>
  );
}

/** Properties of {@link RowTable}. */
interface RowTableProps {
  /** The rows that match the filter. */
  readonly rows: readonly OtherPositionsRow[];
  /** Whether these are assigned positions. */
  readonly assigned: boolean;
  /** The chosen rows. */
  readonly chosen: readonly OtherPositionsRow[];
  /** Whether a new evaluation is running. */
  readonly disabled: boolean;
  /** Called to choose a row or to take it back. */
  readonly onToggle: (row: OtherPositionsRow) => void;
  /** Called to remove the assignments of a row. */
  readonly onRemove: (row: OtherPositionsRow) => void;
}

/**
 * The table of the rows.
 *
 * @param props the properties
 * @returns the table with the number of rows
 */
function RowTable(props: RowTableProps): React.JSX.Element {
  const { rows, assigned, chosen, disabled, onToggle, onRemove } = props;
  const [limit, setLimit] = useState(PAGE_SIZE);
  const chosenIds = new Set(chosen.map(rowId));
  const [first] = chosen;
  if (rows.length === 0) {
    return (
      <p role="status">
        {assigned
          ? 'Keine zugeordnete Position passt zu dieser Auswahl.'
          : 'Keine freie Position passt zu dieser Auswahl.'}
      </p>
    );
  }
  const visible = rows.slice(0, limit);
  return (
    <>
      <p role="status">
        {visible.length.toLocaleString('de-DE')} von {rows.length.toLocaleString('de-DE')} Zeilen
      </p>
      <TableScroll label="Tabelle der Positionen">
        <table>
          <thead>
            <tr>
              {!assigned && <th scope="col">Auswahl</th>}
              <th scope="col">Titel</th>
              <th scope="col">Bereich</th>
              {assigned && <th scope="col">Vorlage</th>}
              <th scope="col" className="amount">
                Häufigkeit
              </th>
              <th scope="col" className="amount">
                Gesamtbetrag
              </th>
              <th scope="col" className="amount">
                Kleinster
              </th>
              <th scope="col" className="amount">
                Größter
              </th>
              {assigned && (
                <th scope="col">
                  <span className="visually-hidden">Aktionen</span>
                </th>
              )}
            </tr>
          </thead>
          <tbody>
            {visible.map((row) => (
              <tr key={rowId(row)}>
                {!assigned && (
                  <td>
                    <input
                      type="checkbox"
                      aria-label={`„${row.title}“, ${areaLabel(row)} wählen`}
                      checked={chosenIds.has(rowId(row))}
                      disabled={
                        disabled || (first !== undefined && first.insuredSum !== row.insuredSum)
                      }
                      onChange={() => {
                        onToggle(row);
                      }}
                    />
                  </td>
                )}
                <th scope="row">
                  {row.title}
                  {row.cluster !== undefined && (
                    <>
                      {' '}
                      <span className="badge">ähnlich</span>
                    </>
                  )}
                </th>
                <td>{areaLabel(row)}</td>
                {assigned && <td>{row.templateTitle ?? '–'}</td>}
                <td className="amount">{row.count.toLocaleString('de-DE')}</td>
                <td className="amount">{formatAmount(row.total)} €</td>
                <td className="amount">{formatAmount(row.smallest)} €</td>
                <td className="amount">{formatAmount(row.largest)} €</td>
                {assigned && (
                  <td>
                    <button
                      type="button"
                      aria-label={`Zuordnung von „${row.title}“ aufheben`}
                      disabled={disabled}
                      onClick={() => {
                        onRemove(row);
                      }}
                    >
                      Zuordnung aufheben
                    </button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </TableScroll>
      {rows.length > visible.length && (
        <button
          type="button"
          onClick={() => {
            setLimit((current) => current + PAGE_SIZE);
          }}
        >
          Weitere anzeigen
        </button>
      )}
    </>
  );
}
