/** Page `/fragen/:id`: an own question to the office (050 US1, US2, FR-003, FR-014; contracts/ui.md). */
import { useCallback } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { LoadState } from '../../shared/ui/LoadState';
import { useLoaded } from '../../shared/ui/useLoaded';
import { Entry } from '../mandates/DetailEntry';
import { closeQuestion, getQuestion, writeEntry, type QuestionEntry } from './questionApi';
import { QuestionThread } from './QuestionThread';
import {
  OFFICE_READS,
  ownChangeProblem,
  QUESTION_STATES,
  questionLoadProblem,
  SUBJECT_UNREADABLE,
} from './questionTexts';

/**
 * Names who wrote an entry; the office appears without the person (050 FR-016).
 *
 * @param entry the entry
 * @returns the name
 */
function writer(entry: QuestionEntry): string {
  return entry.side === 'OFFICE' ? 'Geschäftsstelle' : 'Sie';
}

/**
 * The page.
 *
 * @returns the page
 */
export function QuestionPage(): React.JSX.Element {
  const { id = '' } = useParams();
  const notice = (useLocation().state as { notice?: string } | null)?.notice;
  const load = useCallback(() => getQuestion(id), [id]);
  const loaded = useLoaded(load, questionLoadProblem);
  const { value } = loaded;
  return (
    <section aria-busy={loaded.busy}>
      <h1>{value === undefined ? 'Frage' : (value.question.subject ?? SUBJECT_UNREADABLE)}</h1>
      <LoadState loaded={loaded} progress="Frage wird geladen …" />
      {value !== undefined && (
        <>
          <dl className="entries">
            {value.question.mandateNumber !== null && (
              <Entry label="Mandat">{value.question.mandateNumber}</Entry>
            )}
            <Entry label="Stand">{QUESTION_STATES[value.question.status]}</Entry>
          </dl>
          <QuestionThread
            details={value}
            loaded={loaded}
            writer={writer}
            notice={notice}
            actions={{
              label: 'Ihre Nachricht',
              hint: OFFICE_READS,
              submitLabel: 'Nachricht senden',
              sent: 'Ihre Nachricht ist gesendet.',
              closable: true,
              send: writeEntry,
              close: closeQuestion,
              describeProblem: ownChangeProblem,
            }}
          />
        </>
      )}
      <p>
        <Link to="/fragen">Zu meinen Fragen</Link>
      </p>
    </section>
  );
}
