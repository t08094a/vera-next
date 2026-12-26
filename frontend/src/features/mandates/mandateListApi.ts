/**
 * List of the own mandates (028 contracts/api.md). The term goes in the body of a POST, never in an
 * address, and nothing is kept in the browser (FR-017).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** A page of the list. */
export type MandatePage = components['schemas']['MandatePage'];

/** One line of the list. */
export type MandateSummary = components['schemas']['MandateSummary'];

/** Which mandates are listed. */
export type ListedStatus = components['schemas']['ListedStatus'];

/** Column the list is sorted by. */
export type MandateListSort = components['schemas']['MandateListSort'];

/** Direction of the sorting. */
export type ListDirection = 'ASC' | 'DESC';

/** What is listed. */
export interface MandateListRequest {
  /** The term without outer spaces; empty without filter. */
  readonly query: string;
  /** Which mandates are listed. */
  readonly status: ListedStatus;
  /** The column. */
  readonly sort: MandateListSort;
  /** The direction. */
  readonly direction: ListDirection;
  /** The page, starting at 0. */
  readonly page: number;
}

/** Entries per page. */
const PAGE_SIZE = 50;

/** Messages of failed requests by problem code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Lists own mandates.
 *
 * @param request what is listed
 * @param signal ends the request early
 * @returns the page; it can be an earlier one than requested if there are fewer mandates by now
 */
export function listMandates(
  request: MandateListRequest,
  signal: AbortSignal,
): Promise<MandatePage> {
  const body: components['schemas']['MandateListRequest'] = {
    ...request,
    query: request.query === '' ? null : request.query,
    size: PAGE_SIZE,
  };
  return apiRequest('POST', '/api/mandates/list', body, signal);
}

/**
 * The message of a failed request; never repeats the term.
 *
 * @param error the error
 * @returns the message
 */
export function listProblem(error: unknown): string {
  return (
    (error instanceof ApiProblem ? PROBLEMS[error.code] : undefined) ??
    'Die Mandate konnten nicht geladen werden. Bitte später erneut versuchen.'
  );
}
