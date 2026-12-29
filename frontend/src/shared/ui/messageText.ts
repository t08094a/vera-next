/**
 * Rules of a text a person writes to another person in VERA (046 FR-020, FR-022): queries of the office
 * and their answers. The checks here only help; the server decides.
 */
import { ApiProblem } from '../api/client';

/** Most characters; the server checks it again (046 data-model.md). */
export const MAX_MESSAGE_LENGTH = 2000;

/**
 * Counts the characters as the server does: without spaces at the edges, an emoji as one.
 *
 * @param text the text as entered
 * @returns the number
 */
export function messageLength(text: string): number {
  return Array.from(text.trim()).length;
}

/**
 * The message of a refused text.
 *
 * @param code the code of the server
 * @returns the German message
 */
function textMessage(code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte einen Text eintragen.';
    case 'LENGTH':
      return `Der Text darf höchstens ${MAX_MESSAGE_LENGTH.toLocaleString('de-DE')} Zeichen lang sein.`;
    default:
      return 'Der Text enthält unzulässige Zeichen.';
  }
}

/**
 * Checks a text before it is sent.
 *
 * @param text the text as entered
 * @returns the message, or undefined if nothing is wrong
 */
export function checkMessage(text: string): string | undefined {
  const length = messageLength(text);
  if (length === 0) {
    return textMessage('REQUIRED');
  }
  return length > MAX_MESSAGE_LENGTH ? textMessage('LENGTH') : undefined;
}

/**
 * The message of a text the server refused.
 *
 * @param error the error
 * @returns the message, or undefined if the error does not concern the text
 */
export function refusedMessage(error: unknown): string | undefined {
  const refused = error instanceof ApiProblem ? error.fieldErrors : [];
  const code = refused.find(({ field }) => field === 'text')?.code;
  return code === undefined ? undefined : textMessage(code);
}
