/** Page `/fragen`: the own questions to the office (050 US1, FR-004, FR-014; contracts/ui.md). */
import { useCallback, useState } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { LoadState } from '../../shared/ui/LoadState';
import { StatusBadge } from '../../shared/ui/StatusBadge';
import { TableScroll } from '../../shared/ui/TableScroll';
import { useLoaded } from '../../shared/ui/useLoaded';
import { ListPages } from '../mandates/ListPages';
import { listQuestions, type Question } from './questionApi';
import { listLoadProblem, QUESTION_STATES, SUBJECT_UNREADABLE } from './questionTexts';

/**
 * The page.
 *
 * @returns the page
 */
export function QuestionListPage(): React.JSX.Element {
  const [page, setPage] = useState(0);
  const load = useCallback(() => listQuestions(page), [page]);
  const loaded = useLoaded(load, listLoadProblem);
  const { value } = loaded;
  return (
    <section aria-busy={loaded.busy}>
      <h1>Meine Fragen</h1>
      <p>
        <Link to="/fragen/neu" className="primary">
          Frage stellen
        </Link>
      </p>
      <LoadState loaded={loaded} progress="Fragen werden geladen …" />
      {value?.items.length === 0 && <p>Sie haben noch keine Frage gestellt.</p>}
      {value !== undefined && value.items.length > 0 && <QuestionTable questions={value.items} />}
      {value !== undefined && <ListPages {...value} onPage={setPage} />}
      <p>
        <Link to="/mandate">Zur Mandatsliste</Link>
      </p>
    </section>
  );
}

/**
 * The table.
 *
 * @param props the properties
 * @param props.questions the questions
 * @returns the table in its scroll area
 */
function QuestionTable(props: { readonly questions: readonly Question[] }): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der Fragen">
      <table>
        <thead>
          <tr>
            <th scope="col">Betreff</th>
            <th scope="col">Mandat</th>
            <th scope="col">Letzte Änderung</th>
            <th scope="col">Stand</th>
          </tr>
        </thead>
        <tbody>
          {props.questions.map((question) => (
            <tr key={question.id}>
              <td>
                <Link to={`/fragen/${question.id}`}>{question.subject ?? SUBJECT_UNREADABLE}</Link>
                {question.unread && (
                  <>
                    {' '}
                    <StatusBadge state="running">neu</StatusBadge>
                  </>
                )}
              </td>
              <td>{question.mandateNumber ?? '–'}</td>
              <td>{formatDateTime(question.changedAt)}</td>
              <td>{QUESTION_STATES[question.status]}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
