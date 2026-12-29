/**
 * Review of the insured sums (contracts/openapi.yaml: listDueReviews, countDueReviews, getSumReview,
 * confirmSumReview; 040) with its German texts.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { Mandate } from './mandateFormValues';
import { problemText } from './terminationApi';

/** Why a review is due. */
export type SumReviewReasons = components['schemas']['SumReviewReasons'];

/** State of the review of one mandate. */
export type SumReview = components['schemas']['SumReview'];

/** A mandate whose review is due. */
export type DueReview = components['schemas']['DueReview'];

/** One page of the mandates whose review is due. */
export type DueReviewPage = components['schemas']['DueReviewPage'];

/** Where the prices come from (040 FR-016). */
export const PRICE_SOURCE =
  'Quelle der Preise: LfL-Preistelegramm. Die Angaben dienen nur der Orientierung.';

/** Most characters of the note; the server checks it again (040 FR-007). */
const MAX_NOTE = 500;

/** Conflicts of the confirmation. */
const PROBLEMS: Readonly<Record<string, string>> = {
  REVIEW_NOT_DUE: 'Für dieses Mandat ist keine Überprüfung mehr fällig. Bitte die Seite neu laden.',
  VERSION_OPEN:
    'Inzwischen ist eine Version in Bearbeitung. Mit ihrem Abschluss ist die Überprüfung erledigt.',
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
};

/**
 * Path of the review of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path
 */
function path(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/review`;
}

/**
 * Loads a page of the own mandates whose review is due (040 FR-004).
 *
 * @param page number of the page, from 0
 * @returns the page
 */
export function listDueReviews(page: number): Promise<DueReviewPage> {
  return apiRequest<DueReviewPage>('GET', `/api/mandates/reviews?page=${String(page)}`);
}

/**
 * Counts the own mandates whose review is due (040 FR-005).
 *
 * @returns the number
 */
export async function countDueReviews(): Promise<number> {
  const answer = await apiRequest<components['schemas']['DueReviewCount']>(
    'GET',
    '/api/mandates/reviews/count',
  );
  return answer.dueItems;
}

/**
 * Loads whether the insured sums of a mandate are to be reviewed (040 FR-006).
 *
 * @param mandateId the mandate
 * @returns the state
 */
export function getSumReview(mandateId: string): Promise<SumReview> {
  return apiRequest<SumReview>('GET', path(mandateId));
}

/**
 * Records that the sums were reviewed and stay as they are (040 FR-007).
 *
 * @param mandate the mandate as read
 * @param note the note
 * @returns the mandate with its new version
 */
export function confirmSumReview(mandate: Mandate, note: string): Promise<Mandate> {
  return apiRequest<Mandate>('POST', path(mandate.id), {
    version: mandate.version,
    confirmed: true,
    note,
  });
}

/**
 * Shows a month of the prices.
 *
 * @param month the month as `JJJJ-MM`
 * @returns the German text, for example „November 2023“
 */
function monthText(month: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(`${month}-01T00:00:00Z`));
}

/**
 * A number of years after „vor“ or „nach“.
 *
 * @param years the years
 * @returns the German text, for example „1 Jahr“ or „5 Jahren“
 */
export function yearsText(years: number): string {
  return years === 1 ? '1 Jahr' : `${String(years)} Jahren`;
}

/**
 * Why a review is due, one sentence per reason (contracts/ui.md: Gründe).
 *
 * @param reasons the reasons of the server
 * @returns the texts
 */
export function reasonTexts(reasons: SumReviewReasons): readonly string[] {
  const { overdueAfterYears: years, harvestValue } = reasons;
  const texts: string[] = [];
  if (years !== null) {
    texts.push(`Letzte Überprüfung vor mindestens ${yearsText(years)}`);
  }
  if (harvestValue !== null) {
    const { deviationPercent, pricesBefore, pricesNow } = harvestValue;
    const higher = deviationPercent > 0;
    texts.push(
      `Erntewert: Getreidepreise seit der letzten Überprüfung ${higher ? 'gestiegen' : 'gefallen'}, ` +
        `der Erntewert wäre rund ${String(Math.abs(deviationPercent))} % ${higher ? 'höher' : 'niedriger'} ` +
        `(Stand ${monthText(pricesBefore)} und ${monthText(pricesNow)})`,
    );
  }
  return texts;
}

/**
 * The message of a refused note.
 *
 * @param code the code of the server
 * @returns the German message
 */
function noteMessage(code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte einen Vermerk eintragen.';
    case 'LENGTH':
      return `Der Vermerk darf höchstens ${String(MAX_NOTE)} Zeichen lang sein.`;
    default:
      return 'Der Vermerk enthält unzulässige Zeichen.';
  }
}

/**
 * Checks the note before it is sent, only as a help; the server decides.
 *
 * @param note the note as entered
 * @returns the message, or undefined if nothing is wrong
 */
export function checkNote(note: string): string | undefined {
  const text = note.trim();
  if (text === '') {
    return noteMessage('REQUIRED');
  }
  return Array.from(text).length > MAX_NOTE ? noteMessage('LENGTH') : undefined;
}

/**
 * The message of a note the server refused.
 *
 * @param error the error
 * @returns the message, or undefined if the error does not concern the note
 */
export function refusedNote(error: unknown): string | undefined {
  const refused = error instanceof ApiProblem ? error.fieldErrors : [];
  const code = refused.find(({ field }) => field === 'note')?.code;
  return code === undefined ? undefined : noteMessage(code);
}

/**
 * Describes a failure that does not concern the note.
 *
 * @param error the error
 * @returns the German message
 */
export function sumReviewProblem(error: unknown): string {
  return problemText(error, PROBLEMS);
}
