/**
 * Section „Rückfragen der Geschäftsstelle“ of the mandate page (046 US3, FR-021, FR-022;
 * contracts/ui.md: „Mandat der Vertrauensperson“). Without a query there is no section.
 */
import { useEffect, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { MessageForm } from '../../shared/ui/MessageForm';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Entry } from './DetailEntry';
import {
  answerProblem,
  answerQuery,
  isClosed,
  listMandateQueries,
  type MandateQuery,
} from './officeQueryApi';

/**
 * The section.
 *
 * @param props the properties
 * @param props.mandateId the mandate
 * @returns the section, or nothing without a query
 */
export function OfficeQuerySection(props: {
  readonly mandateId: string;
}): React.JSX.Element | null {
  const { mandateId } = props;
  const [queries, setQueries] = useState<readonly MandateQuery[]>([]);
  const [failed, setFailed] = useState(false);
  const [result, setResult] = useState<Result | undefined>(undefined);
  const [reloads, setReloads] = useState(0);

  useEffect(() => {
    let current = true;
    listMandateQueries(mandateId).then(
      (loaded) => {
        if (current) {
          setQueries(loaded);
          setFailed(false);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setFailed(true);
        }
      },
    );
    return () => {
      current = false;
    };
  }, [mandateId, reloads]);

  /**
   * Sends an answer. A query closed in the meantime is read again; then nothing is left to answer.
   *
   * @param queryId the query
   * @param text the answer
   */
  async function answer(queryId: string, text: string): Promise<void> {
    setResult(undefined);
    try {
      setQueries(await answerQuery(mandateId, queryId, text));
      setResult(succeeded('Die Antwort ist gesendet.'));
    } catch (error: unknown) {
      if (!isClosed(error)) {
        throw error;
      }
      setResult(refused('Die Rückfrage ist inzwischen geschlossen.'));
      setReloads((count) => count + 1);
    }
  }

  if (failed) {
    return <p role="alert">Die Rückfragen der Geschäftsstelle konnten nicht geladen werden.</p>;
  }
  if (queries.length === 0) {
    return null;
  }
  return (
    <section aria-labelledby="office-queries">
      <h2 id="office-queries">Rückfragen der Geschäftsstelle</h2>
      <ResultMessage result={result} />
      {queries.map((query) => (
        <div key={query.id} className="box">
          <Query query={query} />
          {query.status === 'OPEN' && (
            <MessageForm
              label="Ihre Antwort"
              hint="Die Geschäftsstelle liest diesen Text. Danach lässt er sich nicht mehr ändern."
              submitLabel="Antwort senden"
              onSend={(text) => answer(query.id, text)}
              describeProblem={answerProblem}
            />
          )}
        </div>
      ))}
    </section>
  );
}

/**
 * A query with its answer.
 *
 * @param props the properties
 * @param props.query the query
 * @returns question and answer with their times
 */
function Query({ query }: { readonly query: MandateQuery }): React.JSX.Element {
  return (
    <dl className="entries">
      <Entry label={`Rückfrage vom ${formatDateTime(query.askedAt)}`}>{query.question}</Entry>
      {query.answer !== null && query.answeredAt !== null && (
        <Entry label={`Antwort vom ${formatDateTime(query.answeredAt)}`}>{query.answer}</Entry>
      )}
      {query.status === 'CLOSED' && <Entry label="Antwort">ohne Antwort geschlossen</Entry>}
    </dl>
  );
}
