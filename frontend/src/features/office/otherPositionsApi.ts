/**
 * Evaluation of the free positions of all mandates and their assignment to templates (048
 * contracts/api.md, tag office-proposals). No answer names a mandate (FR-016).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { PositionTemplateInput } from '../admin/positionTemplatesApi';

/** Equal titles of a sum and group. */
export type OtherPositionsRow = components['schemas']['OtherPositionsRow'];

/** The evaluation. */
export type OtherPositions = components['schemas']['OtherPositions'];

/** Refers to a row. */
type RowKey = components['schemas']['OtherPositionsRowKey'];

/** The template of an assignment: one that exists or a new one. */
export type AssignmentTemplate =
  { readonly templateId: string } | { readonly template: PositionTemplateInput };

/** Path of the evaluation. */
const BASE = '/api/office/other-positions';

/** Most rows of one assignment, as on the server (048 FR-017). */
export const MAX_ASSIGNED_ROWS = 100;

/**
 * What the server needs to find a row again.
 *
 * @param row the row
 * @returns the reference
 */
function keyOf(row: OtherPositionsRow): RowKey {
  const { insuredSum, group, key } = row;
  return group === undefined ? { insuredSum, key } : { insuredSum, group, key };
}

/**
 * Evaluates all running mandates (048 FR-013); the server logs each call.
 *
 * @param assigned whether to show the assigned positions instead of the free ones
 * @returns the rows
 */
export function evaluateOtherPositions(assigned: boolean): Promise<OtherPositions> {
  return apiRequest('GET', `${BASE}?assigned=${String(assigned)}`);
}

/**
 * Assigns the free positions of rows to a template (048 FR-017).
 *
 * @param rows the rows of one sum
 * @param template the template
 * @returns the number of positions assigned
 */
export async function assignOtherPositions(
  rows: readonly OtherPositionsRow[],
  template: AssignmentTemplate,
): Promise<number> {
  const answer = await apiRequest<components['schemas']['OtherPositionsAssigned']>(
    'POST',
    `${BASE}/assignments`,
    { rows: rows.map(keyOf), ...template },
  );
  return answer.assigned;
}

/**
 * Removes the assignments of a row (048 FR-020).
 *
 * @param row the row
 * @param templateId its template
 * @returns the number of positions that are free again
 */
export async function removeAssignments(
  row: OtherPositionsRow,
  templateId: string,
): Promise<number> {
  const answer = await apiRequest<components['schemas']['AssignmentsRemoved']>(
    'POST',
    `${BASE}/assignment-removals`,
    { row: keyOf(row), templateId },
  );
  return answer.removed;
}

/** Refusals after which the shown rows are out of date. */
export const OUTDATED_CODES: readonly string[] = ['NO_FREE_POSITIONS', 'NO_ASSIGNED_POSITIONS'];

/** Messages by field and code, or by code alone. */
const PROBLEMS: Readonly<Record<string, string>> = {
  NO_FREE_POSITIONS:
    'Mindestens eine Zeile gibt es nicht mehr. Es wurde nichts zugeordnet; die Auswertung ist neu geladen.',
  NO_ASSIGNED_POSITIONS: 'Diese Zuordnung gibt es nicht mehr. Die Auswertung ist neu geladen.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Aktionen in kurzer Zeit. Bitte versuchen Sie es in einigen Minuten noch einmal.',
  SECURITY_EVENT_NOT_RECORDED: 'Der Vorgang konnte nicht protokolliert werden und unterbleibt.',
  RESTORE_IN_PROGRESS:
    'Nach einer Wiederherstellung ist die Auswertung noch gesperrt. Bitte später erneut versuchen.',
  'templateId:UNKNOWN': 'Diese Vorlage gibt es nicht mehr. Bitte wählen Sie eine andere.',
  'rows:SUM_MISMATCH': 'Zeilen und Vorlage gehören zu verschiedenen Summen.',
  'rows:TOO_MANY': 'Bitte höchstens 100 Zeilen auf einmal zuordnen.',
  'template.title:DUPLICATE':
    'Diese Vorlage gibt es schon. Bitte brechen Sie ab und ordnen Sie die Zeilen ihr zu.',
  'template.templates:TOO_MANY': 'Der Katalog fasst höchstens 2.000 Vorlagen.',
  VALIDATION_FAILED: 'Bitte prüfen Sie die Angaben.',
};

/**
 * Describes why evaluation or assignment failed.
 *
 * @param error the error
 * @returns the German message
 */
export function otherPositionsProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const [first] = error.fieldErrors;
    const message =
      (first === undefined ? undefined : PROBLEMS[`${first.field}:${first.code}`]) ??
      PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * A number of positions as text.
 *
 * @param count the number
 * @returns for example „12 Positionen“
 */
export function positionsText(count: number): string {
  return count === 1 ? '1 Position' : `${count.toLocaleString('de-DE')} Positionen`;
}
