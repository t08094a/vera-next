/**
 * Notice above the mandate list that the office answered or closed own questions (050 FR-014;
 * contracts/ui.md: „Wege zur Frage“).
 */
import { Link } from 'react-router';
import { useLoaded } from '../../shared/ui/useLoaded';
import { countUnreadQuestions } from './questionApi';

/**
 * Says that the number is unknown, whatever the reason is.
 *
 * @returns the German message
 */
function countProblem(): string {
  return 'Ob es Antworten auf Ihre Fragen gibt, konnte nicht geladen werden.';
}

/**
 * The notice.
 *
 * @returns the notice with the way to the questions, or nothing without news
 */
export function QuestionNotice(): React.JSX.Element | null {
  const { value: unread = 0, failure } = useLoaded(countUnreadQuestions, countProblem);
  if (failure !== undefined) {
    return <p role="alert">{failure}</p>;
  }
  if (unread === 0) {
    return null;
  }
  return (
    <div className="notice">
      <p>
        {unread === 1
          ? 'Die Geschäftsstelle hat Ihre Frage beantwortet oder abgeschlossen.'
          : `Zu ${unread.toLocaleString('de-DE')} Ihrer Fragen gibt es Neues von der Geschäftsstelle.`}
      </p>
      <p>
        <Link to="/fragen">Fragen ansehen</Link>
      </p>
    </div>
  );
}
