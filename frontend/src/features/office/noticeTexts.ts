/** German texts of the notices to the office (046 contracts/ui.md). */
import { ApiProblem } from '../../shared/api/client';
import type { OfficeNotice, OfficeNoticeProgress } from './officeApi';

/** Status of a missing notice. */
const NOT_FOUND = 404;

/** Names of the kinds of a notice (046 data-model.md). */
export const NOTICE_KINDS: Readonly<Record<OfficeNotice['kind'], string>> = {
  NEW_MANDATE: 'Neues Mandat',
  TAKEN_OVER: 'Übernahme aus dem Altsystem',
  INCREASE: 'Erhöhung',
  DECREASE: 'Reduzierung',
  DATA_CHANGE: 'Datenänderung',
  TERMINATED: 'Kündigung oder Ausschluss',
  TERMINATION_LIFTED: 'Kündigung aufgehoben',
  MANDATE_REMOVED: 'Mandat gelöscht',
  TRANSFERRED: 'Übergabe',
};

/** Names of the states. */
export const NOTICE_STATES: Readonly<Record<OfficeNoticeProgress['status'], string>> = {
  NEW: 'neu',
  SEEN: 'gesehen',
  DONE: 'erledigt',
};

/** Shown after the server found an answer nobody has read yet. */
export const UNREAD_ANSWER = 'Es gibt eine neue Antwort. Bitte lesen Sie sie zuerst.';

/** Conflicts of the steps on a notice. */
const PROBLEMS: Readonly<Record<string, string>> = {
  NOTICE_UNREAD: UNREAD_ANSWER,
  NOTICE_DONE: 'Die Meldung ist inzwischen erledigt. Bitte die Seite neu laden.',
  QUERY_OPEN: 'Zu dieser Meldung ist schon eine Rückfrage offen. Bitte die Seite neu laden.',
  TOO_MANY_QUERIES: 'Zu dieser Meldung gibt es bereits 20 Rückfragen. Weitere sind nicht möglich.',
  MANDATE_NOT_AVAILABLE: 'Das Mandat ist nicht mehr verfügbar.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * What the list says about the last query of a notice.
 *
 * @param progress the state of the notice
 * @returns the mark, or undefined if there is nothing to do
 */
export function queryMark(progress: OfficeNoticeProgress): string | undefined {
  if (progress.query === 'OPEN') {
    return 'Rückfrage offen';
  }
  return progress.query === 'ANSWERED' && progress.status !== 'DONE' ? 'Antwort da' : undefined;
}

/**
 * Stands in place of the policyholder if the mandate cannot be shown.
 *
 * @param state whether the mandate can be shown
 * @returns the text, or undefined if it can
 */
export function missingMandate(state: OfficeNotice['mandateState']): string | undefined {
  switch (state) {
    case 'AVAILABLE':
      return undefined;
    case 'UNAVAILABLE':
      return 'Mandat nicht mehr verfügbar';
    case 'UNREADABLE':
      return 'Mandat derzeit nicht lesbar';
  }
}

/**
 * Tells whether the server refused a step because a new answer waits to be read.
 *
 * @param error the error
 * @returns true if the notice has to be read again
 */
export function isUnread(error: unknown): boolean {
  return error instanceof ApiProblem && error.code === 'NOTICE_UNREAD';
}

/**
 * Describes why a step on a notice failed.
 *
 * @param error the error
 * @returns the German message
 */
export function noticeProblem(error: unknown): string {
  if (error instanceof ApiProblem) {
    const known = PROBLEMS[error.code];
    if (known !== undefined) {
      return known;
    }
    if (error.status === NOT_FOUND) {
      return 'Diese Meldung gibt es nicht.';
    }
  }
  return 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.';
}

/**
 * Describes why notices could not be loaded.
 *
 * @param error the error
 * @param fallback the message without a known reason
 * @returns the German message
 */
export function loadProblem(error: unknown, fallback: string): string {
  if (error instanceof ApiProblem) {
    if (error.status === NOT_FOUND) {
      return 'Diese Meldung gibt es nicht.';
    }
    if (error.code === 'USAGE_LIMIT_EXCEEDED') {
      return PROBLEMS.USAGE_LIMIT_EXCEEDED ?? fallback;
    }
  }
  return fallback;
}
