/** Name and problems of the document of a version, for the preview, printing and saving. */
import { ApiProblem } from '../../shared/api/client';

/** Status code of a missing document. */
const NOT_FOUND = 404;

/**
 * Names the file, if the server does not.
 *
 * @param mandateNumber the mandate number
 * @param number the version
 * @param document the document, if not the certificate
 * @returns the name
 */
export function documentFileName(
  mandateNumber: number,
  number: number,
  document = 'Versicherungsschein',
): string {
  return `${document}-${String(mandateNumber)}-V${String(number)}.pdf`;
}

/**
 * Describes why the document could not be fetched, for the preview, printing and saving (032 FR-031).
 *
 * @param error the error
 * @returns the German message
 */
export function documentProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    if (error.code === 'DOCUMENT_DAMAGED') {
      return 'Dokument beschädigt, bitte Administrator informieren.';
    }
    if (error.code === 'USAGE_LIMIT_EXCEEDED') {
      return 'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.';
    }
    if (error.status === NOT_FOUND) {
      return 'Zu dieser Version ist kein Dokument vorhanden.';
    }
  }
  return 'Das Dokument konnte nicht geladen werden. Bitte später erneut versuchen.';
}
