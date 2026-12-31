/**
 * Questions of trusted persons to the office (contracts/openapi.yaml, tag „questions“; 050
 * contracts/api.md). Subjects and texts go only in bodies, never in an address (FR-017).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** An own question. */
export type Question = components['schemas']['Question'];

/** An own question with its entries. */
export type QuestionDetails = components['schemas']['QuestionDetails'];

/** A page of the own questions. */
export type QuestionPageOfList = components['schemas']['QuestionPage'];

/** What a new question consists of. */
export type QuestionInput = components['schemas']['QuestionInput'];

/** One text of a question. */
export type QuestionEntry = components['schemas']['QuestionEntry'];

/** State of a question. */
export type QuestionStatus = components['schemas']['QuestionStatus'];

/** A question as the office sees it. */
export type OfficeQuestion = components['schemas']['OfficeQuestion'];

/** A question with its entries as the office sees it. */
export type OfficeQuestionDetails = components['schemas']['OfficeQuestionDetails'];

/** A page of the questions of the office. */
export type OfficeQuestionPageOfList = components['schemas']['OfficeQuestionPage'];

/** Path of the own questions. */
const QUESTIONS = '/api/questions';

/** Path of the questions of the office. */
const OFFICE_QUESTIONS = '/api/office/questions';

/** Name of the window event after which the number in the menu of the office is read again. */
export const QUESTIONS_CHANGED_EVENT = 'vera:questions-changed';

/**
 * Loads a page of the own questions, the last changed first (050 FR-004).
 *
 * @param page the page, starting at 0
 * @returns the page
 */
export function listQuestions(page: number): Promise<QuestionPageOfList> {
  return apiRequest('GET', `${QUESTIONS}?page=${String(page)}`);
}

/**
 * Counts the own questions with news from the office (050 FR-014).
 *
 * @returns the number
 */
export async function countUnreadQuestions(): Promise<number> {
  const answer = await apiRequest<components['schemas']['UnreadQuestionCount']>(
    'GET',
    `${QUESTIONS}/count`,
  );
  return answer.unread;
}

/**
 * Asks the office (050 FR-002, FR-003, FR-005).
 *
 * @param input subject, text and mandate
 * @returns the question
 */
export function askQuestion(input: QuestionInput): Promise<QuestionDetails> {
  return apiRequest('POST', QUESTIONS, input);
}

/**
 * Loads an own question; afterwards it counts as read (050 FR-014).
 *
 * @param id the question
 * @returns the question with its entries
 */
export function getQuestion(id: string): Promise<QuestionDetails> {
  return apiRequest('GET', questionPath(QUESTIONS, id));
}

/**
 * Writes to the office below an own question (050 FR-011, FR-015).
 *
 * @param id the question
 * @param text the text
 * @param seenEntries number of entries the person has seen
 * @returns the question with the new entry
 */
export function writeEntry(
  id: string,
  text: string,
  seenEntries: number,
): Promise<QuestionDetails> {
  return apiRequest('POST', `${questionPath(QUESTIONS, id)}/entries`, { text, seenEntries });
}

/**
 * Closes an own question (050 FR-013, FR-015).
 *
 * @param id the question
 * @param seenEntries number of entries the person has seen
 * @returns the closed question
 */
export function closeQuestion(id: string, seenEntries: number): Promise<QuestionDetails> {
  return apiRequest('POST', `${questionPath(QUESTIONS, id)}/completion`, { seenEntries });
}

/**
 * Loads a page of the questions of one state for the office (050 FR-006).
 *
 * @param status the state
 * @param page the page, starting at 0
 * @returns the page
 */
export function listOfficeQuestions(
  status: QuestionStatus,
  page: number,
): Promise<OfficeQuestionPageOfList> {
  return apiRequest('GET', `${OFFICE_QUESTIONS}?status=${status}&page=${String(page)}`);
}

/**
 * Counts the questions that wait for an answer of the office (050 FR-009).
 *
 * @returns the number
 */
export async function countWaitingQuestions(): Promise<number> {
  const answer = await apiRequest<components['schemas']['WaitingQuestionCount']>(
    'GET',
    `${OFFICE_QUESTIONS}/count`,
  );
  return answer.waiting;
}

/**
 * Loads a question for the office (050 FR-007).
 *
 * @param id the question
 * @returns the question with its entries and the phone number
 */
export function getOfficeQuestion(id: string): Promise<OfficeQuestionDetails> {
  return apiRequest('GET', questionPath(OFFICE_QUESTIONS, id));
}

/**
 * Answers a question (050 FR-008, FR-015).
 *
 * @param id the question
 * @param text the answer
 * @param seenEntries number of entries the person has seen
 * @returns the question with the answer
 */
export function answerQuestion(
  id: string,
  text: string,
  seenEntries: number,
): Promise<OfficeQuestionDetails> {
  return changeForOffice(`${questionPath(OFFICE_QUESTIONS, id)}/entries`, { text, seenEntries });
}

/**
 * Closes a question that has an answer (050 FR-013, FR-015).
 *
 * @param id the question
 * @param seenEntries number of entries the person has seen
 * @returns the closed question
 */
export function closeOfficeQuestion(
  id: string,
  seenEntries: number,
): Promise<OfficeQuestionDetails> {
  return changeForOffice(`${questionPath(OFFICE_QUESTIONS, id)}/completion`, { seenEntries });
}

/**
 * Changes a question and tells the menu that another number may wait now (050 FR-009).
 *
 * @param path the path of the change
 * @param body the body
 * @returns the changed question
 */
async function changeForOffice(path: string, body: unknown): Promise<OfficeQuestionDetails> {
  const changed = await apiRequest<OfficeQuestionDetails>('POST', path, body);
  window.dispatchEvent(new Event(QUESTIONS_CHANGED_EVENT));
  return changed;
}

/**
 * Path of a question.
 *
 * @param area the path of its area
 * @param id the question
 * @returns the path
 */
function questionPath(area: string, id: string): string {
  return `${area}/${encodeURIComponent(id)}`;
}
