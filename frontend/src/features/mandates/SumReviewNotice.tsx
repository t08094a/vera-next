/**
 * Notice above the mandate list how many mandates need a review of their insured sums (040 FR-005;
 * contracts/ui.md: „Meine Mandate“).
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { countDueReviews } from './sumReviewApi';

/** Address of the list. */
const LIST = '/mandate/ueberpruefung';

/**
 * The notice; without a due mandate only the link to the list.
 *
 * @returns the notice, or nothing before the number is loaded
 */
export function SumReviewNotice(): React.JSX.Element | null {
  const [due, setDue] = useState<number | 'failed' | undefined>(undefined);

  useEffect(() => {
    let current = true;
    countDueReviews().then(
      (count) => {
        if (current) {
          setDue(count);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setDue('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, []);

  if (due === undefined) {
    return null;
  }
  if (due === 0) {
    return (
      <p>
        <Link to={LIST}>Zur Überprüfung fällig</Link>
      </p>
    );
  }
  if (due === 'failed') {
    return (
      <p role="alert">
        Die Zahl der zur Überprüfung fälligen Mandate konnte nicht geladen werden.{' '}
        <Link to={LIST}>Fällige Mandate ansehen</Link>
      </p>
    );
  }
  return (
    <p className="notice">
      {due === 1 ? '1 Mandat ist' : `${String(due)} Mandate sind`} zur Überprüfung der
      Versicherungssummen fällig. <Link to={LIST}>Fällige Mandate ansehen</Link>
    </p>
  );
}
