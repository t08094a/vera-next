/**
 * Queries of the office to a trusted person (contracts/openapi.yaml: listOpenQueries, listMandateQueries,
 * answerMandateQuery; 046 US3).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** A mandate with an open query. */
export type QueriedMandate = components['schemas']['OpenQueries']['mandates'][number];

/** A query with its answer. */
export type MandateQuery = components['schemas']['MandateQueries']['queries'][number];

/** Conflicts of an answer. */
const PROBLEMS: Readonly<Record<string, string>> = {
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Path of the queries of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path
 */
function path(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/queries`;
}

/**
 * Loads the own mandates with an open query (046 FR-021).
 *
 * @returns the mandates
 */
export async function listOpenQueries(): Promise<readonly QueriedMandate[]> {
  const answer = await apiRequest<components['schemas']['OpenQueries']>(
    'GET',
    '/api/mandates/queries',
  );
  return answer.mandates;
}

/**
 * Loads all queries of a mandate (046 FR-021).
 *
 * @param mandateId the mandate
 * @returns the queries, newest first
 */
export async function listMandateQueries(mandateId: string): Promise<readonly MandateQuery[]> {
  const answer = await apiRequest<components['schemas']['MandateQueries']>('GET', path(mandateId));
  return answer.queries;
}

/**
 * Answers a query (046 FR-022).
 *
 * @param mandateId the mandate
 * @param queryId the query
 * @param text the answer
 * @returns all queries of the mandate afterwards
 */
export async function answerQuery(
  mandateId: string,
  queryId: string,
  text: string,
): Promise<readonly MandateQuery[]> {
  const answer = await apiRequest<components['schemas']['MandateQueries']>(
    'POST',
    `${path(mandateId)}/${encodeURIComponent(queryId)}/answer`,
    { text },
  );
  return answer.queries;
}

/**
 * Tells whether a query was answered or closed in the meantime.
 *
 * @param error the error
 * @returns true if the queries have to be read again
 */
export function isClosed(error: unknown): boolean {
  return error instanceof ApiProblem && error.code === 'QUERY_NOT_OPEN';
}

/**
 * Describes why an answer could not be sent.
 *
 * @param error the error
 * @returns the German message
 */
export function answerProblem(error: unknown): string {
  const known = error instanceof ApiProblem ? PROBLEMS[error.code] : undefined;
  return known ?? 'Die Antwort konnte nicht gesendet werden. Bitte versuchen Sie es erneut.';
}
