/**
 * Page `/geschaeftsstelle/fragen/:id`: a question as the office sees it; both roles answer and close
 * (050 US1, US2, FR-007, FR-008; contracts/ui.md).
 */
import { useCallback } from 'react';
import { Link, useParams } from 'react-router';
import { LoadState } from '../../shared/ui/LoadState';
import { useLoaded } from '../../shared/ui/useLoaded';
import { Entry } from '../mandates/DetailEntry';
import {
  answerQuestion,
  closeOfficeQuestion,
  getOfficeQuestion,
  type OfficeQuestionDetails,
  type QuestionEntry,
} from './questionApi';
import { QuestionThread, type ThreadActions } from './QuestionThread';
import {
  officeChangeProblem,
  QUESTION_STATES,
  questionLoadProblem,
  SUBJECT_UNREADABLE,
} from './questionTexts';

/**
 * Names who wrote an entry, for the office with the account.
 *
 * @param entry the entry
 * @returns the name
 */
function writer(entry: QuestionEntry): string {
  if (entry.side === 'TRUSTED_PERSON') {
    return 'Vertrauensperson';
  }
  return entry.writtenBy === null ? 'Geschäftsstelle' : `Geschäftsstelle (${entry.writtenBy})`;
}

/**
 * What the office may do; closing needs an answer first (050 FR-013).
 *
 * @param entries the entries so far
 * @returns the actions
 */
function officeActions(entries: readonly QuestionEntry[]): ThreadActions<OfficeQuestionDetails> {
  return {
    label: 'Antwort',
    hint: 'Die Vertrauensperson und alle in der Geschäftsstelle lesen diesen Text. Bitte nennen Sie Angaben zu Mitgliedern nur, wenn sie nötig sind.',
    submitLabel: 'Antwort senden',
    sent: 'Die Antwort ist gesendet.',
    closable: entries.some(({ side }) => side === 'OFFICE'),
    send: answerQuestion,
    close: closeOfficeQuestion,
    describeProblem: officeChangeProblem,
  };
}

/**
 * The page.
 *
 * @returns the page
 */
export function OfficeQuestionPage(): React.JSX.Element {
  const { id = '' } = useParams();
  const load = useCallback(() => getOfficeQuestion(id), [id]);
  const loaded = useLoaded(load, questionLoadProblem);
  const { value } = loaded;
  return (
    <section aria-busy={loaded.busy}>
      <h1>{value === undefined ? 'Frage' : (value.question.subject ?? SUBJECT_UNREADABLE)}</h1>
      <LoadState loaded={loaded} progress="Frage wird geladen …" />
      {value !== undefined && (
        <>
          <dl className="entries">
            <Entry label="Vertrauensperson">{value.question.trustedPerson}</Entry>
            <Entry label="Telefon">{value.phone ?? '–'}</Entry>
            {value.question.mandateNumber !== null && (
              <Entry label="Mandat">{value.question.mandateNumber}</Entry>
            )}
            <Entry label="Stand">{QUESTION_STATES[value.question.status]}</Entry>
          </dl>
          <QuestionThread
            details={value}
            loaded={loaded}
            writer={writer}
            actions={officeActions(value.entries)}
          />
        </>
      )}
      <p>
        <Link to="/geschaeftsstelle/fragen">Zu den Fragen</Link>
      </p>
    </section>
  );
}
