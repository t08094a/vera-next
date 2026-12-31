/** Page `/geschaeftsstelle/fragen`: the questions of all trusted persons (050 FR-006; contracts/ui.md). */
import { useCallback, useId, useState } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { LoadState } from '../../shared/ui/LoadState';
import { TableScroll } from '../../shared/ui/TableScroll';
import { useLoaded } from '../../shared/ui/useLoaded';
import { ListPages } from '../mandates/ListPages';
import { listOfficeQuestions, type OfficeQuestion, type QuestionStatus } from './questionApi';
import { listLoadProblem, SUBJECT_UNREADABLE } from './questionTexts';

/** The choices of the state with the text of an empty list. */
const CHOICES: Readonly<Record<QuestionStatus, { label: string; empty: string }>> = {
  WAITING: { label: 'Wartet auf Antwort', empty: 'Es wartet keine Frage auf eine Antwort.' },
  ANSWERED: { label: 'Beantwortet', empty: 'Es gibt keine beantworteten Fragen.' },
  CLOSED: { label: 'Abgeschlossen', empty: 'Es gibt keine abgeschlossenen Fragen.' },
};

/**
 * The page.
 *
 * @returns the page
 */
export function OfficeQuestionListPage(): React.JSX.Element {
  const id = useId();
  const [status, setStatus] = useState<QuestionStatus>('WAITING');
  return (
    <section>
      <h1>Fragen</h1>
      <div className="field">
        <label htmlFor={id}>Stand</label>
        <select
          id={id}
          value={status}
          onChange={(event) => {
            setStatus(event.target.value as QuestionStatus);
          }}
        >
          {Object.entries(CHOICES).map(([value, { label }]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
      </div>
      {/* A new list per state, so rows of the former state never stand below the new one. */}
      <QuestionsOf key={status} status={status} />
    </section>
  );
}

/**
 * The questions of one state.
 *
 * @param props the properties
 * @param props.status the state
 * @returns the list with its pages
 */
function QuestionsOf({ status }: { readonly status: QuestionStatus }): React.JSX.Element {
  const [page, setPage] = useState(0);
  const load = useCallback(() => listOfficeQuestions(status, page), [status, page]);
  const loaded = useLoaded(load, listLoadProblem);
  const { value } = loaded;
  return (
    <div aria-busy={loaded.busy}>
      <LoadState loaded={loaded} progress="Fragen werden geladen …" />
      {value?.items.length === 0 && <p>{CHOICES[status].empty}</p>}
      {value !== undefined && value.items.length > 0 && <QuestionTable questions={value.items} />}
      {value !== undefined && <ListPages {...value} onPage={setPage} />}
    </div>
  );
}

/**
 * The table.
 *
 * @param props the properties
 * @param props.questions the questions
 * @returns the table in its scroll area
 */
function QuestionTable(props: {
  readonly questions: readonly OfficeQuestion[];
}): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der Fragen">
      <table>
        <thead>
          <tr>
            <th scope="col">Betreff</th>
            <th scope="col">Vertrauensperson</th>
            <th scope="col">Mandat</th>
            <th scope="col">Seit</th>
          </tr>
        </thead>
        <tbody>
          {props.questions.map((question) => (
            <tr key={question.id}>
              <td>
                <Link to={`/geschaeftsstelle/fragen/${question.id}`}>
                  {question.subject ?? SUBJECT_UNREADABLE}
                </Link>
              </td>
              <td>{question.trustedPerson}</td>
              <td>{question.mandateNumber ?? '–'}</td>
              <td>{formatDateTime(question.since)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
