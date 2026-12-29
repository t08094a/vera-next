/** Queries of the office to the trusted person of a notice (046 US3, FR-020; contracts/ui.md). */
import { formatDateTime } from '../../shared/format/date';
import { MessageForm } from '../../shared/ui/MessageForm';
import { Entry } from '../mandates/DetailEntry';
import { noticeProblem } from './noticeTexts';
import type { OfficeNoticeDetails } from './officeApi';

/** Properties of {@link NoticeQueries}. */
export interface NoticeQueriesProps {
  /** The queries, newest first. */
  readonly queries: OfficeNoticeDetails['queries'];
  /** Sends a query; missing if the person may not ask or none is possible now. */
  readonly onAsk?: ((text: string) => Promise<void>) | undefined;
}

/**
 * The queries with their answers and the field for a new one.
 *
 * @param props the properties
 * @returns the section
 */
export function NoticeQueries(props: NoticeQueriesProps): React.JSX.Element {
  const { queries, onAsk } = props;
  return (
    <section>
      <h2>Rückfragen</h2>
      {queries.length === 0 && <p>Es gibt keine Rückfragen.</p>}
      {queries.map((query) => (
        <dl key={query.askedAt} className="entries box">
          <Entry
            label={`Rückfrage vom ${formatDateTime(query.askedAt)}${query.askedBy === null ? '' : ` von ${query.askedBy}`}`}
          >
            {query.question}
          </Entry>
          <Entry
            label={
              query.answeredAt === null
                ? 'Antwort'
                : `Antwort der Vertrauensperson vom ${formatDateTime(query.answeredAt)}`
            }
          >
            {query.answer ?? (query.status === 'OPEN' ? 'noch offen' : 'ohne Antwort geschlossen')}
          </Entry>
        </dl>
      ))}
      {onAsk !== undefined && (
        <MessageForm
          label="Rückfrage an die Vertrauensperson"
          hint="Die zuständige Vertrauensperson liest diesen Text."
          submitLabel="Rückfrage senden"
          onSend={onAsk}
          describeProblem={noticeProblem}
        />
      )}
    </section>
  );
}
