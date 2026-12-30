/** German texts of the questions to the office (050 contracts/ui.md). */
import { ApiProblem } from '../../shared/api/client';
import { messageLength } from '../../shared/ui/messageText';
import { RESTORE_PROBLEMS } from '../mandates/restoreProblem';
import type { QuestionStatus } from './questionApi';

/** Names of the states. */
export const QUESTION_STATES: Readonly<Record<QuestionStatus, string>> = {
  WAITING: 'wartet auf Antwort',
  ANSWERED: 'beantwortet',
  CLOSED: 'abgeschlossen',
};

/** Shown instead of a subject that cannot be decrypted. */
export const SUBJECT_UNREADABLE = 'Betreff derzeit nicht lesbar';

/** Said to a trusted person before she writes (050 FR-016). */
export const OFFICE_READS =
  'Geschäftsführer und Schreibkraft lesen diesen Text. Bitte nennen Sie Angaben zu Mitgliedern nur, wenn sie nötig sind.';

/** Fewest characters of a subject; the server checks it again (050 FR-002). */
const MIN_SUBJECT_LENGTH = 3;

/** Most characters of a subject; the server checks it again (050 FR-002). */
const MAX_SUBJECT_LENGTH = 120;

/** Said after a step without a known reason. */
const UNKNOWN = 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.';

/** Said if a question is unknown or belongs to somebody else. */
const NOT_FOUND = 'Diese Frage gibt es nicht.';

/** Refusals of every request, per problem code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED: 'Zu viele Anfragen in kurzer Zeit. Bitte später erneut versuchen.',
};

/** Refusals of a change, per problem code. */
const CHANGE_PROBLEMS: Readonly<Record<string, string>> = {
  ...PROBLEMS,
  QUESTION_CHANGED: 'Inzwischen gibt es einen neuen Beitrag. Bitte lesen Sie ihn zuerst.',
  QUESTION_CLOSED: 'Die Frage ist inzwischen abgeschlossen.',
};

/** Begin of the message about a question that takes no further entries. */
const FULL = 'Zu dieser Frage gibt es schon 50 Beiträge.';

/**
 * Describes a failure.
 *
 * @param error the error
 * @param messages the messages per problem code
 * @param fallback the message without a known reason
 * @returns the German message
 */
function describe(
  error: unknown,
  messages: Readonly<Record<string, string>>,
  fallback: string,
): string {
  if (!(error instanceof ApiProblem)) {
    return fallback;
  }
  return messages[error.code] ?? (error.status === 404 ? NOT_FOUND : fallback);
}

/**
 * Describes why a question could not be loaded.
 *
 * @param error the error
 * @returns the German message
 */
export function questionLoadProblem(error: unknown): string {
  return describe(
    error,
    PROBLEMS,
    'Die Frage konnte nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
}

/**
 * Describes why a list of questions could not be loaded.
 *
 * @param error the error
 * @returns the German message
 */
export function listLoadProblem(error: unknown): string {
  return describe(
    error,
    PROBLEMS,
    'Die Fragen konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
}

/**
 * Describes why a trusted person could not ask, write or close.
 *
 * @param error the error
 * @returns the German message
 */
export function ownChangeProblem(error: unknown): string {
  const messages = {
    ...CHANGE_PROBLEMS,
    TOO_MANY_ENTRIES: `${FULL} Bitte stellen Sie eine neue Frage.`,
  };
  return describe(error, messages, UNKNOWN);
}

/**
 * Describes why the office could not answer or close.
 *
 * @param error the error
 * @returns the German message
 */
export function officeChangeProblem(error: unknown): string {
  const messages = { ...CHANGE_PROBLEMS, TOO_MANY_ENTRIES: `${FULL} Weitere sind nicht möglich.` };
  return describe(error, messages, UNKNOWN);
}

/**
 * The message of a refused subject.
 *
 * @param code the code of the server
 * @returns the German message
 */
function subjectMessage(code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte einen Betreff eintragen.';
    case 'LENGTH':
      return `Der Betreff muss ${String(MIN_SUBJECT_LENGTH)} bis ${String(MAX_SUBJECT_LENGTH)} Zeichen lang sein.`;
    default:
      return 'Der Betreff enthält unzulässige Zeichen.';
  }
}

/**
 * Checks a subject before it is sent; the server decides.
 *
 * @param subject the subject as entered
 * @returns the message, or undefined if nothing is wrong
 */
export function checkSubject(subject: string): string | undefined {
  const length = messageLength(subject);
  if (length === 0) {
    return subjectMessage('REQUIRED');
  }
  return length < MIN_SUBJECT_LENGTH || length > MAX_SUBJECT_LENGTH
    ? subjectMessage('LENGTH')
    : undefined;
}

/**
 * The code of a field the server refused.
 *
 * @param error the error
 * @param field the field
 * @returns the code, or undefined if the error does not concern the field
 */
function refusedCode(error: unknown, field: string): string | undefined {
  const refused = error instanceof ApiProblem ? error.fieldErrors : [];
  return refused.find((entry) => entry.field === field)?.code;
}

/**
 * The message of a subject the server refused.
 *
 * @param error the error
 * @returns the message, or undefined if the error does not concern the subject
 */
export function refusedSubject(error: unknown): string | undefined {
  const code = refusedCode(error, 'subject');
  return code === undefined ? undefined : subjectMessage(code);
}

/**
 * The message of a mandate the server refused.
 *
 * @param error the error
 * @returns the message, or undefined if the error does not concern the mandate
 */
export function refusedMandate(error: unknown): string | undefined {
  return refusedCode(error, 'mandateId') === undefined
    ? undefined
    : 'Zu diesem Mandat können Sie keine Frage stellen. Möglich sind eigene Mandate mit mindestens einer abgeschlossenen Version.';
}
