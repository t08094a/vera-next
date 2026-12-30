/** Menu item „Fragen“ of the office with the number of waiting questions (050 FR-009, contracts/ui.md). */
import { MenuLink } from '../../app/MenuLink';
import { useMenuCount } from '../../app/useMenuCount';
import { countWaitingQuestions, QUESTIONS_CHANGED_EVENT } from './questionApi';

/**
 * The menu item.
 *
 * @returns the link
 */
export function QuestionsMenuLink(): React.JSX.Element {
  const count = useMenuCount(countWaitingQuestions, QUESTIONS_CHANGED_EVENT);
  return <MenuLink to="/geschaeftsstelle/fragen">Fragen{count}</MenuLink>;
}
