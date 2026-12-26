/**
 * Calendar dates in German format (contracts/ui.md). The API carries dates as ISO text
 * (`2026-12-31`); they are shown as `31.12.2026` without time zone conversion.
 */

/** ISO calendar date. */
const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;

/**
 * Shows an ISO date in German format.
 *
 * @param iso the date of the API
 * @returns the date as `TT.MM.JJJJ`
 * @throws {RangeError} if the value is not an ISO date
 */
export function formatDate(iso: string): string {
  const match = ISO_DATE.exec(iso);
  if (match === null) {
    throw new RangeError('Not an ISO date');
  }
  return `${match[3] ?? ''}.${match[2] ?? ''}.${match[1] ?? ''}`;
}

/**
 * Formats a time in German.
 *
 * @param iso the time of the server
 * @returns date and time in Europe/Berlin
 */
export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * Formats the day of a time in German.
 *
 * @param iso the time of the server
 * @returns the date in Europe/Berlin as `TT.MM.JJJJ`
 */
export function formatDay(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}
