/**
 * Page `/haeufige-fragen`: the frequently asked questions for trusted persons, grouped by topic and
 * folded (038 US1, FR-001 to FR-004; contracts/ui.md). The texts come from administrators and are
 * shown as plain text only (plan T-F1). Below them the way to a question to the office (050 FR-001).
 */
import { useEffect, useId, useState } from 'react';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { getFaq, type FaqEntry } from './faqApi';

/**
 * Groups the questions by topic, in the order in which each topic appears first.
 *
 * @param entries the entries in the order of the administrators
 * @returns the entries per topic
 */
function byTopic(entries: readonly FaqEntry[]): ReadonlyMap<string, readonly FaqEntry[]> {
  const topics = new Map<string, FaqEntry[]>();
  for (const entry of entries) {
    const known = topics.get(entry.topic);
    if (known === undefined) {
      topics.set(entry.topic, [entry]);
    } else {
      known.push(entry);
    }
  }
  return topics;
}

/**
 * The page.
 *
 * @returns the page
 */
export function FaqPage(): React.JSX.Element {
  const [entries, setEntries] = useState<readonly FaqEntry[] | undefined>(undefined);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    getFaq().then(
      (loaded) => {
        if (active) {
          setEntries(loaded);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setFailed(true);
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  return (
    <section>
      <h1>Häufige Fragen</h1>
      {failed && (
        <p role="alert">
          Die häufigen Fragen konnten nicht geladen werden. Bitte später erneut versuchen.
        </p>
      )}
      {entries === undefined && !failed && <p aria-busy="true">Häufige Fragen werden geladen …</p>}
      {entries?.length === 0 && <p>Es sind noch keine Fragen hinterlegt.</p>}
      {entries !== undefined &&
        [...byTopic(entries)].map(([topic, questions]) => (
          <Topic key={topic} topic={topic} questions={questions} />
        ))}
      {(entries !== undefined || failed) && (
        <p>
          Ihre Frage ist nicht dabei?{' '}
          <Link to="/fragen/neu">Stellen Sie eine Frage an die Geschäftsstelle</Link>.
        </p>
      )}
    </section>
  );
}

/** Properties of {@link Topic}. */
interface TopicProps {
  /** The heading. */
  readonly topic: string;
  /** The questions of the topic. */
  readonly questions: readonly FaqEntry[];
}

/**
 * The questions of a topic; each opens on its own.
 *
 * @param props the properties
 * @param props.topic the heading
 * @param props.questions the questions of the topic
 * @returns the section
 */
function Topic({ topic, questions }: TopicProps): React.JSX.Element {
  const id = useId();
  return (
    <section aria-labelledby={id}>
      <h2 id={id}>{topic}</h2>
      {questions.map(({ question, answer }) => (
        <details key={question}>
          <summary>{question}</summary>
          <p className="preserve-lines">{answer}</p>
        </details>
      ))}
    </section>
  );
}
