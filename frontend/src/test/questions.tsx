/** Invented questions to the office for tests (050). */
import { render } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import type {
  OfficeQuestion,
  OfficeQuestionDetails,
  Question,
  QuestionDetails,
  QuestionEntry,
} from '../features/questions/questionApi';
import type { StubAnswer } from './session';

/** ID of the question of these tests. */
export const QUESTION_ID = 'QQQQQQQQQQQQQQQQQQQQQQ';

/** What both views of a question have in common. */
const WAITING = {
  id: QUESTION_ID,
  subject: 'Hagelschaden melden',
  mandateNumber: 10001,
  status: 'WAITING',
  askedAt: '2026-03-12T09:15:00Z',
  since: '2026-03-12T09:15:00Z',
  changedAt: '2026-03-12T09:15:00Z',
} as const;

/**
 * An own question that waits for an answer.
 *
 * @param extra fields to change
 * @returns the question
 */
export function question(extra: Partial<Question> = {}): Question {
  return { ...WAITING, unread: false, ...extra };
}

/**
 * The same question as the office sees it.
 *
 * @param extra fields to change
 * @returns the question
 */
export function officeQuestion(extra: Partial<OfficeQuestion> = {}): OfficeQuestion {
  return { ...WAITING, trustedPerson: 'Verena Vertrauen', ...extra };
}

/** The first entry of the question. */
export const ASKED: QuestionEntry = {
  side: 'TRUSTED_PERSON',
  writtenBy: null,
  writtenAt: '2026-03-12T09:15:00Z',
  text: 'Welche Frist gilt?\nBitte um Auskunft.',
};

/** An answer of the office. */
export const ANSWERED: QuestionEntry = {
  side: 'OFFICE',
  writtenBy: null,
  writtenAt: '2026-03-13T08:00:00Z',
  text: 'Vier Tage.',
};

/**
 * An own question with its entries.
 *
 * @param extra fields of the question to change
 * @param entries the entries
 * @returns the details
 */
export function details(
  extra: Partial<Question> = {},
  entries: readonly QuestionEntry[] = [ASKED],
): QuestionDetails {
  return { question: question(extra), entries: [...entries] };
}

/**
 * A question with its entries as the office sees it.
 *
 * @param extra fields of the question to change
 * @param entries the entries
 * @returns the details
 */
export function officeDetails(
  extra: Partial<OfficeQuestion> = {},
  entries: readonly QuestionEntry[] = [ASKED],
): OfficeQuestionDetails {
  return { question: officeQuestion(extra), phone: '0999 123', entries: [...entries] };
}

/**
 * A page of a list of questions.
 *
 * @param items the questions
 * @param extra other values of the page
 * @returns the answer of the server
 */
export function questionList(
  items: readonly (Question | OfficeQuestion)[],
  extra: Readonly<Record<string, number>> = {},
): StubAnswer {
  return { status: 200, body: { items, page: 0, size: 50, totalItems: items.length, ...extra } };
}

/**
 * An answer in the problem format.
 *
 * @param status HTTP status
 * @param code the problem code
 * @param errors refused fields
 * @returns the answer of the server
 */
export function problem(
  status: number,
  code: string,
  errors: readonly { field: string; code: string }[] = [],
): StubAnswer {
  return { status, body: { status, code, errors } };
}

/**
 * Shows pages at their paths.
 *
 * @param pages the pages by path
 * @param start path or place to start at
 * @returns the router
 */
export function renderRoutes(
  pages: Readonly<Record<string, React.JSX.Element>>,
  start: string | { pathname: string; state: unknown },
): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    Object.entries(pages).map(([path, element]) => ({ path, element })),
    { initialEntries: [start] },
  );
  render(<RouterProvider router={router} />);
  return router;
}
